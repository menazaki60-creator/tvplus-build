name: Dead channel check

# One question only: when a channel's stream is dead, does the player stay on that channel and
# show "not available", instead of hopping to the next channel?
on:
  workflow_dispatch:

permissions:
  contents: write

concurrency:
  group: dead-channel
  cancel-in-progress: false

jobs:
  check:
    runs-on: ubuntu-latest
    timeout-minutes: 40
    steps:
      - name: Check out
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Generate debug keystore
        run: |
          if [ ! -f debug.keystore ] && [ -f debug.keystore.b64 ]; then
            base64 -d debug.keystore.b64 > debug.keystore
          fi
          if [ -d app ] && [ ! -f app/debug.keystore ]; then cp debug.keystore app/debug.keystore; fi

      - name: Stamp the build version
        run: |
          code=$(grep '^versionCode=' version.txt | cut -d= -f2 | tr -d ' ')
          [ -n "$code" ] || { echo "version.txt has no versionCode"; exit 1; }
          sed -i "s/versionCode = 1$/versionCode = $code/" app/build.gradle.kts
          sed -i "s/versionName = \"1.0.0\"/versionName = \"1.0.$((code - 1000))\"/" app/build.gradle.kts
          grep -n "versionCode\|versionName" app/build.gradle.kts

      - name: Build the debug APK
        run: |
          chmod +x gradlew
          ./gradlew :app:assembleDebug --no-daemon
          ls -l app/build/outputs/apk/debug/

      - name: Enable KVM
        run: |
          echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
          sudo udevadm control --reload-rules
          sudo udevadm trigger --name-match=kvm

      - name: Drive a dead channel on the emulator
        uses: reactivecircus/android-emulator-runner@v2
        with:
          api-level: 34
          target: google_apis
          arch: x86_64
          profile: tv_1080p
          disable-animations: false
          emulator-options: -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -camera-back none
          script: |
            chmod +x tools/dead-channel-check.sh
            bash tools/dead-channel-check.sh

      - name: Publish the evidence so it can be read back
        if: always()
        run: |
          mkdir -p docs/dead
          cp "${GITHUB_WORKSPACE}/stage.txt" docs/dead/stage.txt || true
          echo "run ${GITHUB_RUN_NUMBER} at $(date -u +%H:%M:%SZ)" > docs/dead/run.txt
          for f in stage.txt verdict.txt ui0.xml ui1.xml ui1b.xml ui2.xml ui3.xml ui4.xml d0.png d1.png d2.png d3.png d_focus.txt d_crash.txt d_log.txt; do
            [ -f "$f" ] && cp "$f" "docs/dead/$f" || true
          done
          ls -l docs/dead || true
          git config user.name "tvplus-ci"
          git config user.email "tvplus-ci@users.noreply.github.com"
          git checkout -B dead-evidence || true
          git add docs/dead
          git commit -m "dead channel: evidence from run ${{ github.run_number }} [skip ci]" || echo "nothing to commit"
          git push -f origin dead-evidence || echo "push skipped"
