# Releasing

Every push is built and tested. When a push to `main` passes, GitHub Actions signs the APK and publishes it as a pre-release called "Test build".

## The signing key

Android only installs an update if it is signed with the same key as the version already installed. **If this key is lost, nobody can update without uninstalling and losing their library.** If someone else gets it, they can make updates that look real.

It is stored in two places: a backup you keep, and GitHub Actions secrets. It never goes in this repo.

### Create it once

Run these in PowerShell. Type passwords only when asked.

1. Create the key. Pick a strong password and save it in your password manager. `-dname` sets the name in the certificate, which anyone can read from the APK, so keep personal details out of it.

   ```powershell
   keytool -genkeypair -v -keystore "$HOME\ratatosk.jks" -alias ratatosk -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Ratatosk"
   ```

2. Give GitHub the key file.

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\ratatosk.jks")) | gh secret set RATATOSK_KEYSTORE_BASE64 -R dapperdodger/ratatosk
   ```

3. Give GitHub the password. Both ask for a value; use the same password for each.

   ```powershell
   gh secret set RATATOSK_KEYSTORE_PASSWORD -R dapperdodger/ratatosk
   ```

   ```powershell
   gh secret set RATATOSK_KEY_PASSWORD -R dapperdodger/ratatosk
   ```

4. Copy `ratatosk.jks` somewhere safe that isn't GitHub or this PC, such as a password manager that stores files or a USB drive.
