# Changelog / История версий

## 0.4.0
- Installed Shazam as the default recognition option, AudD still available; remember selection, long-press ♫? to choose again.
- Receive text shares from Shazam, confirm artist/title, save to track favorites; best-effort public song-page lookup for Shazam links.
- No private Shazam API: open Shazam, tap recognition, share the result back to Radio2007.
- Shazam по умолчанию, AudD как альтернатива; запоминание выбора, смена долгим нажатием ♫?.
- Импорт результата через «Поделиться» → Radio2007, проверка исполнителя и названия, сохранение в избранное; получение данных по публичной ссылке при возможности.
- Открытие Shazam без закрытого API: кнопку распознавания нужно нажать в Shazam, результат вернуть через «Поделиться».

## 0.3.0
- Recognize a playing song with ♫? using a 10-second decoded PCM clip and AudD.
- No microphone recording; no audio files saved to disk. HTTPS request only on explicit tap.
- User-provided API token stored in private non-backup app storage.
- Show result, save to track favorites, or search music services. Recognition is not continuous; last result is marked as such.
- Распознавание песни кнопкой ♫? по 10 секундам декодированного аудиопотока через AudD.
- Без микрофона и сохранения звуковых файлов; HTTPS-запрос только по нажатию.
- Личный API-токен в закрытом хранилище вне бэкапа.
- Результат можно сохранить или найти на агрегаторах. Последний результат отмечен отдельно, автоматического мониторинга нет.
- AudD account/token and available recognition quota are required. / Нужны аккаунт, токен и доступные запросы AudD.

## 0.2.0
- Persistent station trash and restoration; separate favorite tracks and music service searches.
- Artist/title display from stream metadata, with combined ICY title parsing.
- Real playback FFT bars, LED, waveform and mirror overlays; device-native audio EQ presets.
- Interactive rotating/zoomable radio globe with country, region and 35 km locality filters. Genres and geography filter one another.

- Корзина станций с восстановлением; отдельное избранное треков и поиск на музыкальных сервисах.
- Исполнитель и название из метаданных потока.
- Настоящий спектр поверх карты: столбики, LED, осциллограмма и зеркальный вид; системные пресеты эквалайзера.
- Вращающийся глобус с масштабированием и выбором страны, региона или области 35 км. Взаимные фильтры жанров и географии.

Limitations / Ограничения: titles and locations depend on station metadata; no automatic song recognition. Globe coastline is schematic. Visualization needs Android RECORD_AUDIO permission and uses the playback session, not the microphone. EQ/visualizer support is device-dependent. / Названия и координаты зависят от метаданных станций. Границы схематические. Визуализация использует аудиосессию проигрывателя, не микрофон; поддержка зависит от устройства.

## 0.1.0 — initial preview / первая тестовая версия
- Native Java Android application with Radio Browser catalog, search, filters, favorites and cache.
- Media3 background playback and station metadata.
- Four skins, automatic genre selection, two layouts and a schematic world map.
- GitHub Actions APK build.

- Нативное Java-приложение с каталогом Radio Browser, поиском, фильтрами, избранным и кэшем.
- Фоновое воспроизведение Media3 и метаданные.
- Четыре скина, автотема, два вида интерфейса и схематическая карта мира.
- Сборка APK через GitHub Actions.

Known limitations / Ограничения: station coverage depends on the public directory; geographic data and track titles may be absent; no equalizer, custom skin import or real-time spectrum yet. / Нет эквалайзера, импорта скинов и реального спектроанализатора; координаты и названия треков зависят от источников.
