# 🎵 Yandex Music Lite (Changan CS55 Plus Fork)

<div align="center">

<img src="docs/assets/logo.png" width="130" alt="Yandex Music Lite Logo" />

# Yandex Music Lite · Fork

[![Fork](https://img.shields.io/badge/Fork%20of-KorenskoyR%2FYandexMusicLite-FF9900.svg?style=for-the-badge&logo=github&logoColor=white)](https://github.com/KorenskoyR/YandexMusicLite)
[![Android](https://img.shields.io/badge/Platform-Android%207.1%2B-3DDC84.svg?style=for-the-badge&logo=android&logoColor=white)](https://android.com)
[![Release](https://img.shields.io/badge/Release-Latest-FF3366.svg?style=for-the-badge)](https://github.com/scanek/YandexMusicLite/releases/latest)
[![License](https://img.shields.io/badge/License-GPL--3.0-2A2E38.svg?style=for-the-badge)](LICENSE)
[![Language](https://img.shields.io/badge/Kotlin-100%25-7F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)

### Быстрый и лёгкий клиент Яндекс Музыки для Android-магнитол и смартфонов

**Форк проекта [`KorenskoyR/YandexMusicLite`](https://github.com/KorenskoyR/YandexMusicLite)**, доработанный и адаптированный под головное устройство **Changan CS55 Plus** (Android 9 / API 28, без Google-сервисов, MTK8666, экран 1920×720) и другие автомобильные ШГУ.

[📥 Скачать актуальный APK](https://github.com/scanek/YandexMusicLite/releases/latest) • [🔧 Изменения форка](#-что-доработано-в-форке) • [❗ Требования](#-требования) • [✨ Возможности](#-основные-возможности) • [🚗 Режим «В авто»](#-специально-для-автомобиля-car-mode) • [🛠 Сборка](#-сборка-из-исходников)

</div>

---

## 🔧 Что доработано в форке

Этот репозиторий — активный форк [`KorenskoyR/YandexMusicLite`](https://github.com/KorenskoyR/YandexMusicLite) (`applicationId = ru.scanek.yandexmusiclite`): может устанавливаться независимо от оригинала, обновляется из собственных GitHub Releases и включает ряд доработок под автомобильные головные устройства:

- **Отдельная сборка, подпись и автообновления**: собственный ID пакета `ru.scanek.yandexmusiclite`, проверка и установка свежих релизов напрямую из [`scanek/YandexMusicLite/releases`](https://github.com/scanek/YandexMusicLite/releases/latest), без блокирующего оверлея проверки подписи.
- **Аудиотракт для автомобильных ШГУ (`FixedOutputRate` + 300 мс буфер)**: вывод аудио приводится к нативной частоте микшера устройства ([`FixedOutputRate.kt`](app/src/main/java/com/korenskoy/yandexmusic/data/player/FixedOutputRate.kt)) с фиксированным PCM-буфером `AudioTrack` 300 мс — без заиканий и плавающей задержки на магнитолах.
- **Поддержка Poweramp Equalizer**: интеграция системного эквалайзера ([`SystemEqualizer.kt`](app/src/main/java/com/korenskoy/yandexmusic/data/player/SystemEqualizer.kt)) с распознаванием `com.maxmpz.equalizer` в дополнение ко встроенному 10-полосному EQ.
- **Живое Яндекс Радио (`radio.yandex.ru`)**: полный перенос вкладки и авто-источника радио на реальные HLS AAC-потоки [`radio.api.music.yandex.net`](app/src/main/java/com/korenskoy/yandexmusic/data/network/YandexRadioApi.kt) — 33 преднастроенные и подгружаемые станции с категориями, количеством слушателей, FM-шкалой приёмника и избранными пресетами.
- **Обложки и метаданные эфира в режиме «В авто»**:
  - Периодическое обновление текущего трека (`Исполнитель — Название`) и обложки эфира (`yandexCover` / `externalCover` с фоллбэком на логотип станции) при прослушивании радио.
  - Полноценное отображение названия трека в эфире и обложки без белого фона/рамок в [`CarScreen`](app/src/main/java/com/korenskoy/yandexmusic/presentation/car/CarScreen.kt), полноэкранном плеере и мини-плеере, с аккуратным фоллбэком на инициал станции при отсутствии картинки.


---

## ❗ Требования

Для воспроизведения музыки и радио необходима **активная подписка Яндекс Плюс** на аккаунте Яндекс ID. Без активной подписки воспроизведение недоступно.

- **Минимальная версия Android**: Android 7.1 (API 25)
- **Целевой SDK**: API 36 (проверено на Android 9 / API 28 на ШГУ Changan CS55 Plus)
- **Авторизация**: через Яндекс ID (WebView или вход по коду через `ya.ru/device` с телефона — удобно для магнитол без браузера и GMS)

---

## 📸 Скриншоты интерфейса

<div align="center">
  <img src="docs/assets/showcase.jpg" alt="Скриншоты интерфейса Yandex Music Lite" />
</div>

<details>
<summary><b>🔍 Посмотреть отдельные экраны (базовый интерфейс)</b></summary>
<br/>

<div align="center">

| [🌊 Моя волна](docs/assets/wave.jpg) | [☀️ Дневная тема](docs/assets/day.jpg) | [▶️ Плеер](docs/assets/player.jpg) |
| :---: | :---: | :---: |
| <a href="docs/assets/wave.jpg"><img src="docs/assets/wave.jpg" width="220" alt="Моя волна" /></a> | <a href="docs/assets/day.jpg"><img src="docs/assets/day.jpg" width="220" alt="Дневная тема" /></a> | <a href="docs/assets/player.jpg"><img src="docs/assets/player.jpg" width="220" alt="Плеер" /></a> |

| [📋 Очередь](docs/assets/queue.jpg) | [🔍 Поиск](docs/assets/search.jpg) | [🎵 Моя музыка](docs/assets/library.jpg) |
| :---: | :---: | :---: |
| <a href="docs/assets/queue.jpg"><img src="docs/assets/queue.jpg" width="220" alt="Очередь" /></a> | <a href="docs/assets/search.jpg"><img src="docs/assets/search.jpg" width="220" alt="Поиск" /></a> | <a href="docs/assets/library.jpg"><img src="docs/assets/library.jpg" width="220" alt="Моя музыка" /></a> |

| [📻 Радио](docs/assets/radio.jpg) | [⚙️ Настройки](docs/assets/settings.jpg) | [🚗 Режим «В авто»](docs/assets/car.jpg) |
| :---: | :---: | :---: |
| <a href="docs/assets/radio.jpg"><img src="docs/assets/radio.jpg" width="220" alt="Радио" /></a> | <a href="docs/assets/settings.jpg"><img src="docs/assets/settings.jpg" width="220" alt="Настройки" /></a> | <a href="docs/assets/car.jpg"><img src="docs/assets/car.jpg" width="320" alt="В авто" /></a> |

| [☀️ В авто: дневная тема](docs/assets/car-day.jpg) | [🚘 В авто: 1920×720 (3 колонки)](docs/assets/car-wide.jpg) |
| :---: | :---: |
| <a href="docs/assets/car-day.jpg"><img src="docs/assets/car-day.jpg" width="320" alt="В авто: дневная тема" /></a> | <a href="docs/assets/car-wide.jpg"><img src="docs/assets/car-wide.jpg" width="460" alt="Широкоформатный режим В авто 1920×720 (3 колонки)" /></a> |

</div>

</details>

---

## ✨ Основные возможности

- 🌊 **«Моя волна» в одно касание**: настройка характера, настроения и языка, запуск волны по любому треку.
- ▶️ **Выбор при запуске**: что включать сразу — «Продолжить» (трек, волну или последнюю станцию), «Мою волну» или «Радио», и какой экран открывать: последний раздел, «Моя волна», «Радио» или «В авто».
- ⚡ **Быстрый старт и лёгкий режим**: быстрая загрузка на бюджетных смартфонах и автомобильных ШГУ, автоматический/ручной облегчённый режим анимаций (`HiFiLite`).
- 🎨 **Монохромный стиль Hi-Fi и темы**: дневная (светлая) и ночная (тёмная) темы с переключением по расписанию, динамический оттенок фона от обложки, опциональный полноэкранный режим без системных панелей.
- 🎚️ **Эквалайзер**: встроенный 10-полосный EQ (31 Гц – 16 кГц, ±12 дБ, 13 пресетов, пользовательские профили, лимитер без клиппинга) и интеграция с системным EQ / Poweramp Equalizer.
- 📻 **Яндекс Радио в прямом эфире**: потоки `radio.yandex.ru` (HLS AAC), FM-шкала, категории, нормализация громкости (в т.ч. компенсация тихих разговорных станций), избранные станции, отображение текущего трека и обложки.
- 👆 **Удобный плеер и очередь**: жесты открытия/закрытия, свайпы по обложке, режимы повтора и перемешивания, редактирование очереди (перетаскивание и удаление свайпом), тексты песен.
- ❤️ **Медиатека, плейлисты и поиск**: «Мне нравится», новинки, топ-чарт, страницы артистов и альбомов, создание/редактирование плейлистов, голосовой поиск.
- 📶 **Устойчивость к плохой связи**: предзагрузка следующих треков и резервный кэш в дороге, автоподстройка битрейта при просадке сети и активная проверка, что интернет действительно есть (Wi-Fi без сети не считается связью).
- 💾 **Офлайн и локальная музыка**: сохранение треков/альбомов/плейлистов во внутреннюю память, на SD-карту или USB-флешку; воспроизведение собственных аудиофайлов с устройства с чтением тегов и обложек.
- 🚫 **Фильтры контента**: опциональный пропуск треков 18+ (`Explicit`) и треков с пометкой ИИ.
- 🔍 **Гибкое масштабирование**: автоподбор масштаба (50–200%), адаптация под сплит-экраны и нестандартные разрешения магнитол.
- 📱 **Виджеты и системная интеграция**: 5 виджетов рабочего стола («Строка», «Плеер», «Обложка», «Радио» — станция в один тап без запуска приложения, «Радио-эфир» 4×2 — станция и её трек без бегущей строки), кнопки управления в шторке, поддержка кнопок руля и автозапуска.
- 🔄 **Обновления и диагностика**: встроенный апдейтер через GitHub Releases (с проверкой SHA-256), журнал воспроизведения и отчёт о сбоях.

---

## 🚗 Специально для автомобиля (Car Mode)

Экран «В авто» оптимизирован под управление за рулём и широкие экраны вроде **1920×720**:
- **3 колонки на широких ШГУ**: блок управления с крупной ручкой и кольцом прогресса, список «Далее» / «Станции» с доком источников, и крупная обложка — раскладку можно закрепить в настройках.
- **Выбор стороны руля**: основные органы управления переносятся ближе к водителю (левый/правый руль).
- **Быстрые источники**: «Моя волна», «Мне нравится», «Радио», «Хиты», «Скачанные» / локальная музыка в одно касание.
- **Прямой эфир в авто**: пресеты любимых радиостанций, отображение исполнителя и песни в реальном времени, а также обложки текущего трека или логотипа станции.
- **Тексты песен, плейлисты и часы**: крупный текст песни поверх обложки, добавление трека в плейлист прямо из авто-режима и приборные часы с датой.

---

## 📲 Как установить и обновиться

1. Перейдите в раздел [**Releases**](https://github.com/scanek/YandexMusicLite/releases/latest) этого форка и скачайте файл **`YandexMusicLite.apk`**.
2. Откройте APK на смартфоне или магнитоле и разрешите установку из неизвестных источников.
3. Запустите приложение и войдите в аккаунт Яндекс ID (через браузер/WebView или по коду на `ya.ru/device`).
4. Дальнейшие версии можно устанавливать прямо из приложения: **Настройки → О приложении → Проверить обновления**.

> При переходе с оригинала (`com.korenskoy.yandexmusic`) на форк (`ru.scanek.yandexmusiclite`) приложения устанавливаются рядом как разные пакеты и не затирают друг друга.

---

## 🛠 Сборка из исходников

Для сборки проекта нужны:
- **JDK**: 21 (или 17+, для Robolectric SDK 35 рекомендуется JDK 21)
- **Android SDK**: `compileSdk = 37`, `minSdk = 25`, `targetSdk = 36`
- **Gradle**: 9.x (через `./gradlew`)

```bash
# Клонирование форка
git clone https://github.com/scanek/YandexMusicLite.git
cd YandexMusicLite

# Отладочная сборка
./gradlew assembleDebug

# Unit-тесты и Android Lint (warningsAsErrors = true)
./gradlew testDebugUnitTest lintDebug
```

В репозитории настроены GitHub Actions:
- [`ci.yml`](.github/workflows/ci.yml) — Gitleaks (поиск секретов), Detekt (статический анализ), `testDebugUnitTest`, `lintDebug`, `assembleDebug`.
- [`release.yml`](.github/workflows/release.yml) — unit-тесты, сборка подписанного Release APK по секретам репозитория и публикация в GitHub Releases.

---

## 🏗 Архитектура и стек

- **Архитектура**: Clean Architecture + MVVM; центральный процессный контроллер воспроизведения `PlaybackController`.
- **UI**: Jetpack Compose (Material 3, Edge-to-Edge, `WindowInsets`, Predictive Back).
- **DI**: Dagger Hilt.
- **Аудио**: AndroidX Media3 (два `ExoPlayer` с кроссфейдом, `MediaLibraryService`, `MediaSession`, [`FixedOutputRate`](app/src/main/java/com/korenskoy/yandexmusic/data/player/FixedOutputRate.kt), [`SystemEqualizer`](app/src/main/java/com/korenskoy/yandexmusic/data/player/SystemEqualizer.kt)).
- **Сеть и сериализация**: Retrofit 3, OkHttp 5, KotlinX Serialization (`YandexMusicApi` + неавторизованный `YandexRadioApi`).
- **Асинхронность и хранение**: Kotlin Coroutines, Flow/StateFlow, Room, DataStore Preferences, Coil 3.
- **Фон и виджеты**: WorkManager, Jetpack Glance.
- **Качество и оптимизация**: Detekt, Android Lint (`warningsAsErrors`), Gitleaks, R8, Resource Shrinking, Baseline Profile.

---

## 📄 Лицензия и благодарности

- Оригинальный проект: [`KorenskoyR/YandexMusicLite`](https://github.com/KorenskoyR/YandexMusicLite) — огромная благодарность автору за дизайн, архитектуру и основу плеера.
- Лицензия: [GNU GPL v3.0](LICENSE). Исходный код форка открыт и распространяется на условиях той же лицензии GPL-3.0.
