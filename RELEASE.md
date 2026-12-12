# Owner release checklist

1. Review the source diff, package ID and version. Keep the same application ID and production certificate for every update. Increase versionCode above every published build, including corrective releases. Test prior data compatibility on a separate installation with synthetic records.
2. Follow the README build instructions. Require passing JVM tests and review both lint reports. Inspect the merged release manifest, permissions and APK contents. Reject debug flags, test classes, private files or unexpected dependencies.
3. Keep the production key offline and separate from CI. Use Android SDK Build Tools 34.0.0. The following example assumes the tools are on PATH and the owner supplies a private keystore path in $KeyStore. Use protected password prompts. Never type a password as a command argument.

```powershell
$unsigned = 'app/build/outputs/apk/release/ExpenseTracker3-release-unsigned.apk'
$apk = 'ExpenseTracker3-1.2.1.apk'
zipalign -v 4 $unsigned aligned.apk
if ($LASTEXITCODE) { throw 'Alignment failed' }
apksigner sign --ks $KeyStore --ks-key-alias expensetracker3-release --out $apk aligned.apk
if ($LASTEXITCODE) { throw 'Signing failed' }
zipalign -c -v 4 $apk
if ($LASTEXITCODE) { throw 'Alignment check failed' }
apksigner verify --verbose --print-certs $apk
if ($LASTEXITCODE) { throw 'Signature check failed' }
aapt dump badging $apk
Get-FileHash $apk -Algorithm SHA256
```

4. Compare the signer SHA-256 against the owner's trusted record and verify the package, version and absence of application-debuggable. Preserve two independent encrypted key backups, the alias and separate password recovery. Test recovery privately. Losing the key can prevent updates. Never edit the signed APK.
5. On a fresh test phone check zero categories, create one, set ₹500 Cash and enter ₹80. Expect ₹420 and one expense. Check UPI isolation, receipts, corrections, backdating and deletion. Remove the category and check historical labels, totals and the exported workbook in a spreadsheet reader. Check both themes across all tabs, navigation, large text, keyboard, resume, restart and reboot. Check notification denial, exact alarm fallback, reboot rescheduling and both third-day reminders when feasible. Record device, OS, results and deferred cases.
6. Publish manually only after acceptance. Review every staged file, including hidden workflow files, attribution, personalization and licensing. Push the reviewed source to the owner's repository. Confirm CI, tag the tested commit (v1.2.1 for this build), then create a release with the signed APK, its SHA-256, public certificate fingerprint and update notes. Exclude private material, local logs, debug and unsigned APKs. If a problem appears, suspend distribution and ship a higher-code correction with the same key. Avoid uninstalling or downgrading over stored data.
