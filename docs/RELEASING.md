# Releasing

Every push is built and tested. When a push to `main` passes, GitHub Actions signs the APK and publishes it as a pre-release called "Test build".

## The signing key

Android only installs an update if it is signed with the same key as the version already installed. **If this key is lost, nobody can update without uninstalling and losing their library.** If someone else gets it, they can make updates that look real.

**GitHub is not a backup.** It has a copy for signing builds, but nobody can download it again. Your own copies are the only ones you can get back, and they are useless without the password. Keep two, in different places, and keep the password in your password manager. The key never goes in this repo.

The build refuses to publish an APK signed with any other key. If the key ever has to change, update the fingerprint in `.github/scripts/check-apk.sh`.

### Create it once

Run these in PowerShell. Type passwords only when asked. If `keytool` isn't found, install JDK 17 and open a new window.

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

4. Copy `ratatosk.jks` to two safe places that aren't GitHub or this PC, such as a password manager that stores files and a USB drive.

5. Check that each copy opens. Change the path to where the copy is, and type the password when asked.

   ```powershell
   keytool -list -v -keystore "E:\ratatosk.jks"
   ```

   The SHA256 line should start with `94:C1:2C:37` and end with `9C:DF:88:69`.
