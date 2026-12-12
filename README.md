# Radio2007 ♡
**Alternative radio, straight out of your 2007 playlist.**

[![Android build](https://github.com/knowsbetteralex/Radio2007/actions/workflows/android.yml/badge.svg)](https://github.com/knowsbetteralex/Radio2007/actions/workflows/android.yml)
**[⬇ Latest APK / Скачать APK](https://github.com/knowsbetteralex/Radio2007/releases/latest)** · [All builds / Сборки](https://github.com/knowsbetteralex/Radio2007/actions) · [Changelog](CHANGELOG.md)

## English
A native Android player for alternative rock, emo, screamo, metal, punk, hardcore, goth, shoegaze and related genres.

- Live station directory from Radio Browser, genre/country filters, text search, favorites and cached catalog.
- Media3 background playback, system media controls, stream metadata when supplied.
- Purple Tears, Pink Heartbreak, Black Forest, Soft Forest, automatic genre-based theme.
- Card and compact Winamp-inspired layouts; portrait and landscape.
- Animated schematic world map with actual station coordinates when provided. No GPS permission.
- Station information, bitrate, language, genres and website. Long-press or open ⋮ on a station for favorites or trash. Track hearts save songs separately, with music-service searches.
- Interactive globe with genre-aware stations and country/region/35 km locality filters; real audio visualizations and device EQ presets.

## Русский
Нативный Android-проигрыватель альтернативного рока, эмо, скримо, металла, панка, хардкора, готики, шугейза и смежных жанров.

- Обновляемый каталог Radio Browser, поиск, фильтры по жанрам и странам, избранное и локальный кэш.
- Фоновое воспроизведение Media3, системное управление, название трека при наличии метаданных.
- Четыре скина: фиолетовый эмо, розовый эмо, чёрный лес и милый лес; автоматический выбор по жанру.
- Карточки или компактный вид в духе Winamp; портретная и альбомная ориентация.
- Схематическая анимированная карта с реальными координатами, если их передала станция.
- Информация о станции, сайт, битрейт, язык. Долгое нажатие или ⋮ открывает избранное и корзину станции. Сердечко у трека сохраняет композицию отдельно; доступны поиски на агрегаторах.
- Глобус с взаимными фильтрами жанра и географии, выбором страны, региона и области 35 км; реальные визуализации и системные пресеты эквалайзера.

## Song recognition / Распознавание треков
Play a station and tap ♫? beside the track heart. Choose installed Shazam (default) or AudD and optionally remember the choice. Long-press ♫? to change it. With Shazam, tap its recognition button, then use Share → Radio2007 and confirm the artist/title to save in favorites. Link-only shares attempt a public song-page metadata lookup; missing fields are editable. Radio2007 does not use a private Shazam API and cannot automatically start recognition or receive its result. For the built-in AudD option, enter your own AudD API token from https://dashboard.audd.io/. The app sends ten seconds of decoded radio audio (not the microphone) to https://api.audd.io/ only upon request. AudD may charge for requests; check https://audd.io/pricing/. A match can be saved or searched on music platforms. No audio clip is written to storage; the token is kept in private non-backup storage. Manage or remove it via ⋮ → Song recognition settings.

Включите станцию и нажмите ♫? рядом с сердечком трека. Выберите установленный Shazam (по умолчанию) или AudD и при желании запомните выбор. Долгое нажатие ♫? меняет способ. В Shazam нажмите кнопку распознавания, затем «Поделиться» → Radio2007, проверьте поля и сохраните трек. Если передана только ссылка, приложение пытается прочитать публичную страницу песни; недостающие поля можно заполнить вручную. Автоматический запуск распознавания и возврат результата через закрытый API Shazam не используются. Для встроенного AudD введите личный API-токен AudD (https://dashboard.audd.io/). По нажатию отправляется десятисекундный фрагмент декодированного радиопотока, не микрофона. AudD может тарифицировать запросы. Найденный трек можно сохранить или найти на агрегаторе. Звук не записывается на диск; токен находится в приватном хранилище без бэкапа. Изменить/удалить токен: ⋮ → Настройки распознавания.

## Build / Сборка
Java 17, Android SDK 35, Gradle 8.9, Android Gradle Plugin 8.7.3.
Run `gradle :app:assembleDebug` or use the Android GitHub Actions workflow.
APK: `app/build/outputs/apk/debug/app-debug.apk`.

CI builds an installable debug APK. For stable update signing configure a private keystore in the future; debug keys may differ between runners.
The app does not rebroadcast audio. Streams are played directly from station servers. Directory source: [Radio Browser](https://www.radio-browser.info/); its data and station metadata may be incomplete or inaccurate. HTTP streams are supported for legacy stations. No location permission, no account, no ads added by this app.
