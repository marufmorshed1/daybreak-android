# Security policy

Daybreak is an early-stage Android project. Please do not post security-sensitive details in a public issue.

For a private report, use GitHub's private vulnerability reporting if it is enabled for this repository, or contact the repository owner through GitHub.

Do not commit Firebase service-account files, signing keys, local properties, environment files, or other credentials. `google-services.json` is kept outside version control; Firebase access is enforced by Authentication and the deployed Firestore rules.
