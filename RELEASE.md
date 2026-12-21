# CalNyx build + GitHub release (one command)

Project folder VS Code-e open kore terminal-e shudhu eta run koro:

```bash
./release.sh
```

Bas. Script nijei korbe:

1. Java / Android SDK / GitHub CLI check
2. Sob change commit
3. Notun version tag (latest tag theke auto patch bump, jemon
   `v3.4.2` -> `v3.4.3`) — APK-r versionName ei tag thekei ashe
4. Release APK build (`assembleRelease`)
5. Code + tag GitHub-e push
6. APK shoho GitHub Release publish (`CalNyx-v3.4.3.apk`)

VS Code theke click kore chalate chaile:
**Terminal > Run Task > "CalNyx: Build + Push + GitHub Release"**

## Version nije dite chaile

```bash
./release.sh v3.5.0                          # exact version
./release.sh v3.5.0 "Clipboard fix"          # version + commit message
./release.sh --minor                         # v3.4.2 -> v3.5.0
./release.sh --major                         # v3.4.2 -> v4.0.0
./release.sh --dry-run                       # shudhu plan dekho, kichu change hobe na
./release.sh -y                              # confirmation prompt chara
```

## Ekbar setup (prothom bar)

- **JDK 17** ba tar upore
- **Android SDK** (platform 37.2) — `ANDROID_HOME` set thakle, ba
  `~/Android/Sdk`-te thakle script nijei khuje nibe
- **GitHub CLI** — install kore ekbar login:
  ```bash
  gh auth login
  ```

Gradle install na thakleo cholbe: script Gradle 9.9.4 ekbar download
kore `gradlew` wrapper baniye commit kore dibe, porer bar theke
wrapper diyei build hobe.

## Kichu note

- Build fail hole script tag-ta muche dey — code fix kore abar
  `./release.sh` run korlei same version-e retry hobe.
- Push/release majhkhane fail hole abar run koro — same version
  reuse hobe, double bump hobe na.
- Release APK ekhon debug key diye sign hoy (`app/build.gradle.kts`-e
  release buildType-e debug signingConfig deoa ache). Play Store-e
  dite chaile alada keystore lagbe.
- Windows-e Git Bash ba WSL theke chalao (bash script).
