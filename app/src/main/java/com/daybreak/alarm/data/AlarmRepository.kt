package com.daybreak.alarm.data

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.daybreak.alarm.alarms.AlarmScheduler
import com.daybreak.alarm.model.AlarmSchedule
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class SyncState(val configured: Boolean, val signedInAs: String?, val message: String)

class AlarmRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val _alarms = MutableStateFlow(AlarmStore.read(appContext))
    val alarms: StateFlow<List<AlarmSchedule>> = _alarms
    private val _sync = MutableStateFlow(SyncState(false, null, "Set up Firebase to sync alarms across devices"))
    val sync: StateFlow<SyncState> = _sync
    private var auth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null
    private var registration: com.google.firebase.firestore.ListenerRegistration? = null
    private var currentUid: String? = null

    init {
        runCatching {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                auth = FirebaseAuth.getInstance()
                firestore = FirebaseFirestore.getInstance()
            }
        }
        auth?.addAuthStateListener { handleAuthChange(it.currentUser?.uid, it.currentUser?.email ?: it.currentUser?.phoneNumber) }
    }

    fun upsert(alarm: AlarmSchedule) {
        val normalized = alarm.copy(label = alarm.label.trim().take(64).ifBlank { "Alarm" }, updatedAt = System.currentTimeMillis())
        val next = _alarms.value.filterNot { it.id == normalized.id } + normalized
        persistAndSchedule(next)
        writeRemote(normalized)
    }

    fun delete(id: String) {
        AlarmScheduler.cancel(appContext, id)
        persist(_alarms.value.filterNot { it.id == id })
        currentCollection()?.document(id)?.delete()
    }

    fun setEnabled(id: String, enabled: Boolean) {
        val alarm = _alarms.value.firstOrNull { it.id == id } ?: return
        val changed = alarm.copy(enabled = enabled, updatedAt = System.currentTimeMillis())
        persistAndSchedule(_alarms.value.map { if (it.id == id) changed else it })
        writeRemote(changed)
    }

    fun signOut() {
        registration?.remove(); registration = null
        auth?.signOut()
        _sync.value = SyncState(_sync.value.configured, null, "Alarms stay on this phone")
    }

    suspend fun signIn(activity: Activity) {
        val firebaseAuth = auth ?: error("Add your Firebase project config before turning on sync.")
        val webClientId = googleWebClientIdResource(activity)
        if (webClientId == 0) error("Google sign-in isn't enabled in this Firebase project yet.")
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(activity.getString(webClientId))
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
        val response = try {
            CredentialManager.create(activity).getCredential(activity, request)
        } catch (_: NoCredentialException) {
            error("No Google account is available on this device. Add one in Android settings and try again.")
        }
        val credential = response.credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            error("Choose a Google account to continue.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    suspend fun signInWithEmail(email: String, password: String) {
        val firebaseAuth = auth ?: error("Add your Firebase project config before turning on sync.")
        require(!isDisposableEmail(email)) { "Temporary email services aren't supported. Use a regular email address." }
        firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun createEmailAccount(email: String, password: String) {
        val firebaseAuth = auth ?: error("Add your Firebase project config before turning on sync.")
        require(!isDisposableEmail(email)) { "Temporary email services aren't supported. Use a regular email address." }
        require(password.length >= 8) { "Use a password with at least 8 characters." }
        firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    fun startPhoneSignIn(
        activity: Activity,
        phoneNumber: String,
        onCodeSent: (String, PhoneAuthProvider.ForceResendingToken) -> Unit,
        onCompleted: (PhoneAuthCredential) -> Unit,
        onFailure: (Exception) -> Unit,
    ) {
        val firebaseAuth = auth ?: run { onFailure(IllegalStateException("Add your Firebase project config before turning on sync.")); return }
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) = onCompleted(credential)
            override fun onVerificationFailed(exception: com.google.firebase.FirebaseException) = onFailure(exception)
            override fun onCodeSent(verificationId: String, token: PhoneAuthProvider.ForceResendingToken) = onCodeSent(verificationId, token)
        }
        val options = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(phoneNumber.trim())
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun confirmPhoneCode(verificationId: String, code: String) {
        val firebaseAuth = auth ?: error("Add your Firebase project config before turning on sync.")
        firebaseAuth.signInWithCredential(PhoneAuthProvider.getCredential(verificationId, code.trim())).await()
    }

    suspend fun completePhoneSignIn(credential: PhoneAuthCredential) {
        val firebaseAuth = auth ?: error("Add your Firebase project config before turning on sync.")
        firebaseAuth.signInWithCredential(credential).await()
    }

    private fun handleAuthChange(uid: String?, email: String?) {
        val ready = auth != null
        if (uid == currentUid) {
            val message = when {
                uid != null -> "Syncing your devices"
                ready -> "Alarms saved on this phone"
                auth == null -> "Set up Firebase to sync alarms across devices"
                else -> "Firebase isn't configured; alarms stay on this phone"
            }
            _sync.value = SyncState(ready, email, message)
            return
        }
        registration?.remove(); registration = null
        val previousOwner = AlarmStore.ownerUid(appContext)
        if (uid != null && previousOwner != null && previousOwner != uid) {
            AlarmScheduler.cancelAll(appContext, _alarms.value)
            persist(emptyList())
        }
        currentUid = uid
        if (uid == null) {
            val message = when {
                ready -> "Alarms saved on this phone"
                auth == null -> "Set up Firebase to sync alarms across devices"
                else -> "Firebase isn't configured; alarms stay on this phone"
            }
            _sync.value = SyncState(ready, null, message)
            return
        }
        val collection = firestore?.collection("users")?.document(uid)?.collection("alarms") ?: return
        val localAtSignIn = _alarms.value
        _sync.value = SyncState(true, email, "Connecting your alarms")
        AlarmStore.setOwnerUid(appContext, uid)

        collection.get(Source.SERVER).addOnSuccessListener { serverSnapshot ->
            val remote = serverSnapshot.documents.mapNotNull { it.toAlarm() }
            val merged = if (previousOwner == null) {
                (remote + localAtSignIn).groupBy { it.id }.values.map { versions -> versions.maxBy { it.updatedAt } }
            } else {
                remote
            }
            persistAndSchedule(merged)
            if (previousOwner == null) {
                val batch = firestore!!.batch()
                merged.forEach { batch.set(collection.document(it.id), it.toMap()) }
                batch.commit().addOnCompleteListener { attachListener(uid, email) }
            } else {
                attachListener(uid, email)
            }
        }.addOnFailureListener {
            _sync.value = SyncState(true, email, "Offline · changes will sync when connected")
            attachListener(uid, email)
        }
    }

    private fun attachListener(uid: String, email: String?) {
        registration?.remove()
        registration = firestore?.collection("users")?.document(uid)?.collection("alarms")
            ?.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    _sync.value = SyncState(true, email, "Offline · changes will sync when connected")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val remote = snapshot.documents.mapNotNull { it.toAlarm() }
                val next = if (snapshot.metadata.isFromCache) {
                    (remote + _alarms.value).groupBy { it.id }.values.map { versions -> versions.maxBy { it.updatedAt } }
                } else remote
                persistAndSchedule(next)
                _sync.value = SyncState(true, email, if (snapshot.metadata.isFromCache) "Offline · saved on this phone" else "Synced across devices")
            }
    }

    private fun writeRemote(alarm: AlarmSchedule) {
        currentCollection()?.document(alarm.id)?.set(alarm.toMap())
    }

    private fun currentCollection() = currentUid?.let { uid -> firestore?.collection("users")?.document(uid)?.collection("alarms") }

    private fun googleWebClientIdResource(context: Context): Int =
        context.resources.getIdentifier("default_web_client_id", "string", context.packageName)

    private fun persistAndSchedule(alarms: List<AlarmSchedule>) {
        val previousIds = _alarms.value.map { it.id }.toSet()
        val currentIds = alarms.map { it.id }.toSet()
        _alarms.value.filter { it.id in previousIds - currentIds }.forEach { AlarmScheduler.cancel(appContext, it.id) }
        persist(alarms)
        AlarmScheduler.cancelAll(appContext, alarms)
        alarms.filter { it.enabled }.forEach { AlarmScheduler.schedule(appContext, it) }
    }

    private fun persist(alarms: List<AlarmSchedule>) {
        val sorted = alarms.sortedWith(compareBy<AlarmSchedule>({ it.hour }, { it.minute }, { it.label.lowercase() }))
        AlarmStore.write(appContext, sorted)
        _alarms.value = sorted
    }

    private fun AlarmSchedule.toMap(): Map<String, Any> = mapOf(
        "id" to id, "hour" to hour, "minute" to minute, "label" to label,
        "days" to days, "enabled" to enabled, "tone" to tone,
        "snoozeMinutes" to snoozeMinutes, "vibrate" to vibrate,
        "gentleRise" to gentleRise, "updatedAt" to updatedAt,
    )

    private fun com.google.firebase.firestore.DocumentSnapshot.toAlarm(): AlarmSchedule? = runCatching {
        val dayValues = get("days") as? List<*> ?: emptyList<Any>()
        AlarmSchedule(
            id = getString("id") ?: id,
            hour = getLong("hour")?.toInt() ?: return null,
            minute = getLong("minute")?.toInt() ?: return null,
            label = getString("label")?.take(64) ?: "Alarm",
            days = dayValues.mapNotNull { (it as? Number)?.toInt() }.filter { it in 1..7 }.distinct(),
            enabled = getBoolean("enabled") ?: true,
            tone = getString("tone")?.takeIf { it in setOf("Dawn", "Soft chime", "Birdsong") } ?: "Dawn",
            snoozeMinutes = (getLong("snoozeMinutes")?.toInt() ?: 9).coerceIn(5, 15),
            vibrate = getBoolean("vibrate") ?: true,
            gentleRise = getBoolean("gentleRise") ?: true,
            updatedAt = getLong("updatedAt") ?: 0L,
        ).takeIf { it.hour in 0..23 && it.minute in 0..59 }
    }.getOrNull()

    companion object {
        private val disposableEmailDomains = setOf(
            "10minutemail.com", "10minutemail.net", "dispostable.com", "emailondeck.com",
            "fakeinbox.com", "getnada.com", "guerrillamail.com", "guerrillamail.net",
            "maildrop.cc", "mailinator.com", "mohmal.com", "sharklasers.com",
            "temp-mail.com", "temp-mail.io", "temp-mail.org", "tempmail.com", "tempmail.net",
            "tempail.com", "throwawaymail.com", "trashmail.com", "yopmail.com",
        )

        fun isDisposableEmail(email: String): Boolean {
            val normalized = email.trim().lowercase()
            if (normalized.count { it == '@' } != 1) return false
            val domain = normalized.substringAfterLast('@')
            return disposableEmailDomains.any { domain == it || domain.endsWith(".$it") }
        }

        @Volatile private var instance: AlarmRepository? = null
        fun get(context: Context): AlarmRepository = instance ?: synchronized(this) {
            instance ?: AlarmRepository(context.applicationContext).also { instance = it }
        }
    }
}
