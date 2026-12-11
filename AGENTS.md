# Radio2007 developer notes
- Native Android Java; keep UI and service independent. Playback lives in RadioService, activity controls via MediaController.
- Catalog comes from Radio Browser; use station UUID, deduplicate resolved URLs, honor hidebroken, handle outages and incomplete geo metadata.
- Do not use extremist imagery or hateful symbols in skins. Friendly retro alternative aesthetic only.
- Never put private signing keys, tokens or passwords in source control.
- Update versionCode/versionName and bilingual CHANGELOG for releases. Run :app:assembleDebug and test playback, rotation, background controls, offline cache and skins on a device.
