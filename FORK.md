# Форк BYDMate

Это форк [AndyShaman/BYDMate](https://github.com/AndyShaman/BYDMate): `bolatbekb/BYDMate`. Форк самостоятельный: добавляет свои функции и регулярно забирает изменения автора. Цель — головные устройства BYD DiLink машин Leopard и Denza: SoC Qualcomm SM7325 (Snapdragon 778G), Android 12 (API 31); под эту платформу оцениваются скорость, память и анимации. Основа — релиз автора 5.2.1 (`0dc66281`); версия форка — `versionName` в `app/build.gradle.kts`. Как пользоваться приложением — [README.md](README.md); здесь — чем форк отличается от оригинала и как его поддерживать.

Пути `.kt` даны от `app/src/main/kotlin/com/bydmate/app/`, `bricks-core/<Файл>.kt` — от `bricks-core/src/main/kotlin/com/bydmate/bricks/`.

## Что добавлено

| Функция | Где в приложении | Код |
|---|---|---|
| **Главная и «Моя панель»** | | |
| Выбор главной: «Стандартная», «Стойка KX», «Стойка Integra», «Моя панель». Темы Graphite и «Две энергии» живут плитками; старые id (`graphite`, `layers`, `hybrid`, `cdrive`) ведут на «Мою панель» | Настройки → Внешний вид → «Главный экран» | `ui/home/HomeStyle.kt`, `ui/settings/HomeStylePickerBlock.kt`, `fork/bricks/RetiredHomes.kt` |
| «Моя панель»: главная из плиток, сетка 12×6, до 5 страниц (см. «Конструктор») | правка — долгое нажатие на стоянке | `bricks-core`, `fork/bricks`, `ui/home/bricks` |
| Пилюли по центру строки состояния «Моей панели», не больше двух: температуры (салон / снаружи), PM2.5 (салон / снаружи, если есть датчик), «ВВБ / Бак» (уровень, остаток, влезет до полного, до полного в %), запас хода (наш расчёт) | Настройки → Внешний вид → «Моя панель» | `bricks-core/StatusPills.kt`, `ui/home/bricks/StatusPillsRow.kt` |
| Плитка «Graphite» (12×6): запас хода, поездки с графиком, плеер; внизу три из четырёх — климат, галерея, погода, текущая поездка | каталог → «На всю страницу» | `ui/home/bricks/custom/graphite`, карточки `ui/graphite` |
| Плитка «Две энергии» (12×6): объёмные батарея Blade и бак, запасы, кВт·ч и литры, температуры, обороты | «На всю страницу» | `ui/home/bricks/custom/twoenergies`, сцена `ui/home/layers` |
| Плитка «Кластер» (12×6, только PHEV): приборы ДВС и моторов, запасы, ВВБ и бак, режим EV/PHEV, климат, погода | «На всю страницу» | `ui/home/bricks/custom/cluster` |
| Плитка «Приложение» (4×6…8×6, до двух): любое приложение на плитке — сетка выбора, «Отдавать системе», «Запускать сразу»; одним пальцем — приложению, двумя: влево-вправо — страницы, долгое — редактор; старые «Карты навигатора» показывают навигатор приборки | «Кастомные» | `ui/home/bricks/custom/navmap`, `fork/navtile` |
| Плитка «Подвеска» (DiSus, только чтение): уровень (вкл. сверхнизкий/сверхвысокий), подъём/опускание, клиренс и высота; шапка с редактируемым названием, как у других плиток | каталог → «Машина» | `fork/disus`, `ui/home/bricks/custom/disus` |
| Плитка «До Нового года»: дни до 1 января крупно и часы/минуты/секунды вживую, гирлянда и снег; в последние сутки — часы крупно, 1 января — «С Новым годом!», год автоматический; 1×1, 2×1, 3×1, 3×2 | каталог «Инфо» | `ui/home/bricks/NewYearBrick.kt`, `bricks-core/.../NewYear.kt`, `strings_fork_new_year.xml` |
| Плитка «Климат: кнопки»: обогрев руля, обогрев и обдув передних сидений, тап — следующий уровень по кругу, двойной тап — окошко выбора уровня (кубики + «Выкл/1/2/3», текущий выделен); команда та же, что у автоматизаций; Leopard 8 — 3 уровня у передних сидений и руля; в настройках плитки выбираются показываемые кнопки; размеры 1×1 (одна кнопка) и 2×1 (две) — прямо из каталога, на них новая кнопка заменяет прежнюю; кнопки задних сидений скрыты (команда не сработала) | каталог «Машина» | `ui/home/bricks/ClimateKeysBrick.kt`, `ui/home/bricks/edit/ClimateKeysRows.kt`, `fork/bricks/climate`, `bricks-core/.../ClimateKeys.kt` |
| Панель плеера у плавающего виджета (вкл. в настройках виджета): вид «Близнец» (карточка рядом: авто/справа/слева) или «Полоса» (снизу/сверху; опускается под выдвинутые кнопки виджета), только пока играет музыка (после паузы прячется через 5 с): обложка, трек, прогресс, ⏮ ⏯ ⏭, тап по обложке — приложение-источник; сторона — где больше места | «Плавающий виджет» | `fork/widget/WidgetMusicPanel.kt`, `fork/widget/MusicPanel*.kt` |
| Ретро-главные «Стойка KX» и «Стойка Integra»: кассетная дека с управлением музыкой; на электромобиле — без бака и бензина, со здоровьем батареи (SOH) | «Главный экран» | `ui/home/kenwood`, `ui/home/onkyo` |
| Быстрое открытие: первый кадр без ожидания базы, тип машины и значения плиток — с прошлого запуска | — | `fork/startup`, `fork/bricks/BrickWarm.kt` |
| **Запас хода и топливо** | | |
| Плитка «Запас хода»: общий / ВВБ / ДВС — цифра машины и прогноз BYDMate; остатки (заряд % и кВт·ч, бак % и литры) и «до полного» ВВБ и бака; все показатели настраиваются | каталог → «Запас хода» | `bricks-core` (метрики `range.*`), `fork/metrics/MetricSources.kt` |
| Честный прогноз запаса: A — по истории, B — баланс энергии, C — расход машины за 50 км + история; сравнение с машиной, выбор варианта для главной | Настройки → «Мой автомобиль» | `fork/range` (prefs `bydmate_fork_my_car`, `range_variant`) |
| Кривая бака (PHEV): литры по проценту бака; учится на поездках (края бака пишет учёт поездок форка при любом источнике данных, поездки до заправки склеиваются в отрезки ≈5 %) и подтверждённых заправках | «Мой автомобиль»; детали поездки | `fork/tank`, `fork/tank/LiveTankEdges.kt` |
| Учёт заправок и расходов: чеки, сверка по полным бакам, черновики по уровню бака, сводка: стоимость владения (всего, в месяц, за км, прогноз на год), графики по месяцам и цены км, экономия против условной бензиновой машины (расход и цена бензина — в «Настройках учёта»), импорт из Fuelio | Настройки → «Расходы» | `fork/ledger` |
| Расход и деньги PHEV: если ВВБ в поездке зарядилась, расход хранится с минусом и стоит 0 | «Поездки», TRIP 1/2 | `fork/hybrid` |
| Снимки вида: «Моя панель», тема, цветовая схема и «Оформление» — сохранить с названием (до 10) и вернуть одной кнопкой | Настройки → «Внешний вид» → «Сохранённый вид» | `fork/look`, `ui/settings/LookSnapshotsBlock.kt` |
| Новый вид автора (стекло, капсулы, «колодцы») только в «Классике»; в остальных схемах — карточки и цвета схемы | все экраны автора | `ui/skin/SkinPolish.kt` |
| **Погода** | | |
| Open-Meteo без ключей: плитка «Погода», погода в «Graphite» и «Кластере»; одна точка прогноза (GPS или город); запрос раз в 30 мин, только если погода на экране | «Моя панель» | `fork/weather`, `ui/home/bricks/wx` |
| **HUD** | | |
| Свои значки манёвров (43 PNG): свой → значок BYDMate → картинка навигатора | Настройки → «Дисплей» → HUD (по умолчанию выкл.) | `fork/hud`, `assets/navi_fork`, `tools/hud-icons` |
| **Плеер и Я.Музыка** | | |
| Карточка плеера: тап открывает играющее приложение, «Мне нравится», «Перемешать» | плитка «Graphite» | `ui/graphite/GraphiteMedia*.kt` |
| Действие «Я.Музыка Car»: 22 команды плеера `app.yamusic.car`; в журнал — только команда | Автоматизация → «Приложения» | `fork/automation/YamusicCar*.kt` |
| «Голос с запросом»: условие «начало фразы + что угодно», хвост фразы подставляется блоком «🎤 запрос» (`{query}`) в ссылку, YouTube и поиск Я.Музыка Car (играть / показать список); несколько вариантов фразы — через «или», без других условий; проверка — с примером запроса; запрос не пишется в журнал; нужны StreamTube 0.4.0+ и Я.Музыка Car 1.1.50+ (более старая версия — подсказка «обновите», сохранять не мешает) | Автоматизация → условие «Голос с запросом» | `fork/voicequery`, `fork/automation/StreamTube.kt` |
| Действие «YouTube» (играть / искать) и настройка «Приложение для YouTube» (авто / StreamTube / YouTube): StreamTube по `streamtube://`, при отказе — штатный YouTube | Автоматизация → «Приложения»; Настройки → Ассистент | `fork/automation/StreamTube.kt`, `fork/automation/YoutubeAppPrefs.kt`, `fork/automation/ui/YoutubeActionControls.kt`, `fork/automation/AppVersion.kt`, `fork/automation/ui/MinVersionNote.kt`, `ui/settings/YoutubeAppBlock.kt` |
| Библиотека сценариев: готовые сценарии из `scenarios/` репозитория (группы, версии, 7 языков), проверка совместимости (версия BYDMate, датчики и команды машины, EV/PHEV, приложения), добавление выключенным через окно импорта | Сценарии → «Библиотека» | `fork/library`, `scenarios/` |
| **Диагностика** | | |
| Проверка батареи по ячейкам (поток GB, только чтение): честные замеры, вердикт «норма / следить / в сервис», история, CSV | «Статус и монитор» → «Диагностика батареи»; «Машина» → нажатие на «Батарея сейчас» или «Лимиты BMS» → выбор «Ячейки сейчас» (окно автора) или «Диагностика ВВБ» | `fork/cells` |
| Условия сценариев на PHEV: «Режим EV/HEV» (равен / не равен EV или HEV) и «Температура ОЖ» (где найден датчик) | Сценарии → условие | `fork/automation/PowertrainTriggers.kt` |
| Условие сценариев «Стоим (P), мин»: минуты на стоянке в P (счётчик между проверками) | Сценарии → условие | `fork/automation/ParkedFor.kt` |
| Готовые сценарии ДХО (выключены): «ДХО на стоянке» через 10 мин, «ДХО в движении» | Сценарии (при первом запуске) | `fork/automation/DrlRuleTemplates.kt` |
| Температуры моторов, инверторов и ОЖ по fid, найденным автоподбором без выбора модели | «Машина» → «Моторы», «Топливо» | `fork/cells/motors`, `fork/cells/coolant`, `fork/fidprobe` |
| Запись параметров по списку (fid scan), только чтение | «Сервис и данные» | `fork/fidscan` |
| Предупреждения: важность, гистерезис, слежение в фоне и карточка поверх окон, плитка «Центр сообщений» | Настройки → «Предупреждения» | `fork/alerts` |
| **Поездки** | | |
| Учёт поездки на цикл зажигания: «в пути» / «стоянка», км на ДВС и электротяге; пустые литры и км ДВС дописываются в поездки автора; журнал поездок — в «Записать лог» | карточка «Текущая поездка» | `fork/trips` |
| Выгрузка поездок в CSV без GPS и идентификаторов машины | Настройки → «Приложение» | `fork/trips/TripCsv.kt` |
| **Обновления** | | |
| Обновления из релизов форка; фоновая закачка, установка только на P; опция nightly | при открытии; Настройки → «Приложение» | `fork/update`, `fork/ForkConfig.kt` |
| «Что нового»: сначала версии форка из `release-notes/v*.md` (nightly с пометкой, по-русски при любом языке), ниже версии автора | Настройки → «Справка и о приложении» → «Что нового» | `buildSrc/.../docs/ForkReleaseNotes.kt` |
| **Оформление** | | |
| 23 тёмных и 4 светлые схемы (Porcelain, Ivory, Aluminium, Paper) под переключатель темы автора; «Оформление» (шрифт, материал, рельеф, края 2.5D), см. «Скины» | Настройки → Внешний вид | `ui/skin`, `ui/theme/Skins.kt`, `ui/theme/SkinBydColors.kt` |
| **Прочее** | | |
| Демо-режим: имитация поездки и 90 дней истории в отдельной базе | Настройки → Приложение | `demo` |
| Нет ссылок на донаты автора: ни всплывающей просьбы, ни кнопок в настройках, ни строки в окне диагностики; «О приложении» ведёт на форк и называет автора | — | `fork/ForkConfig.kt` |
| Скриншот с панелями машины через ADB, задержка 5 с | Настройки → Приложение | `fork/ScreenshotTaker.kt` |
| Окно, панели машины и dpi в шапке лога | «Записать лог» | `fork/DisplayInfo.kt` |
| Свои имена бэкапов `bydmate_fork_backup_*`; бэкапы оригинала не удаляются | «Сервис и данные» | `ForkBackupNames` |
| Новогодняя шапочка на виджете в декабре | Настройки → «Виджет» | `fork/widget` (`santa_hat`) |

### Своя база учёта `fork_ledger.db`
Отдельная Room-база (`fork/ledger/data`, `LedgerDatabase`, не связана с `AppDatabase`): схема автора не меняется. Версия 2 (`MIGRATION_1_2`) добавила `trip_tank` — процент бака на краях поездок на бензине. В демо — своя копия, без бэкапа. Бэкап — `LedgerBackup` (`fork/ledger/backup`): `BackupManager` кладёт снимок в zip как `fork_ledger.db`, при восстановлении проверяет его во временном файле и подменяет после базы автора. Объём бака хранится не в учёте, а в настройке автора «Объём бака» (`fuel_tank_liters`, `fork/tank/TankVolume.kt`): одно значение для «Моего автомобиля», учёта и настроек автора; объём, записанный старыми сборками в учёт, переносится туда один раз. `LedgerLiveWatcher` стартует в `BYDMateApp.onCreate`, кроме демо.

### Своя база ячеек `fork_cells.db`
Room-база `fork/cells/data` (`CellsDatabase`, схема `app/schemas/com.bydmate.app.fork.cells.data.CellsDatabase/1.json`), в демо — `fork_cells_demo.db`; prefs `bydmate_fork_cells` / `bydmate_fork_cells_demo`. В бэкап не входит, VIN не хранится, снимки удаляет только «Очистить». CSV — `Download/bydmate-cells-<yyyyMMdd-HHmmss>.csv` (UTF-8 с BOM, `;`). Запуск — `CellsStartup.start(this)` в `BYDMateApp.onCreate`.
Поток ячеек (`fork/cells/helper/CellTapDaemon.kt`): слушатель-наследник `AbsBYDAutoGBListener`. Только на Android 10/11 (DiLink 3/4): если 10 с нет кадров — прокси `IBYDAutoListener` (`CellProxyListener.kt`, ловит и `onDataChanged`), попеременно до первого кадра, не больше 3 попыток прокси за сеанс; отвергнутый прошивкой прокси больше не пробуется. На Android 12 (DiLink 5) — только наследник, как раньше. Состояние потока — раздел `cells stream (fork)` в «Записать лог» (`fork/cells/CellsDiagnostics.kt`).

### Картинки ретро-стоек
Фото кассет — `res/drawable-nodpi/cassette_*.webp` (WebP без потерь). Из PNG: `CWEBP_DIR=<папка с cwebp и dwebp> tools/webp.sh` — сверяет каждый пиксель и удаляет PNG.

### Картинки и шрифты
- Дизайн Graphite — `tools/graphite/design/` (в APK не попадает).
- Иконки `res/drawable/gr_ic_*.xml`: `python3 tools/graphite/icons.py tools/graphite/icons app/src/main/res/drawable`.
- Фото галереи `res/drawable-nodpi/gr_photo_*.webp` из `tools/graphite/img_src/`: `CWEBP_DIR=<папка с cwebp> tools/graphite/photos.sh` (920×440, lossy WebP ≤ 60 КБ; нужна Java 17).
- Inter (`res/font/gr_inter.ttf`) и Rajdhani (`res/font/gr_rajdhani.ttf`, © 2014 Indian Type Foundry; без кириллицы — только крупные числа) — SIL OFL 1.1, `assets/licenses/inter-OFL.txt`, `rajdhani-OFL.txt`.
- Шрифты скинов `res/font/skin_exo2.ttf`, `skin_manrope.ttf`, `skin_roboto_condensed.ttf` — SIL OFL 1.1, `assets/licenses/{exo2,manrope,robotocondensed}-OFL.txt`.

### Оптимизации опроса машины
- `EnergyDataReader.isAvailable()` кешируется на 30 с.
- `SharedAdaptiveLoop` при выключенном экране опрашивает раз в 5 с вместо 1 с.
- Главные получают данные не чаще раза в секунду и только при изменении (`ui/home/HomeDataFlow.kt`, `ui/home/common/FlowSampling.kt`); анимации — от общих часов 12 кадров/с, которые стоят вне экрана (`GraphiteClock.kt`).
- В файлах автора — `WidgetController`, см. таблицу правок.

## Конструктор (bricks)

- **Модули.** Чистая логика (раскладка, сетка, каталог, размеры, погода, шаблоны) — `bricks-core` (plain Kotlin/JVM, свои тесты); приложение — `fork/bricks`, `ui/home/bricks`; строки — `strings_fork_bricks.xml`.
- **Типы и размеры.** `bricks-core/BrickTypes.kt` (`BrickTypeSpec`: `custom` — своё оформление, `fixedParts` — состав не настраивается). Размеры — `BrickSize` в `bricks-core/Layout.kt` (1×1…6×1, 3×2, 4×2, 3×3, 4×3, 3×4, 4×4, 6×4; особые 1×2, 4×6…8×6, 12×6). Форма и масштаб размера — `bricks-core/SizeRule.kt`: клетка / строка / столбик / коробка / страница; S до 3 клеток, M 4…9, L от 10. Допустимые размеры плитки — правило `SizeRule` (формы, границы ширины/высоты, «широкие строки» 6×1, либо `only`), не список.
- **Раскладка по размеру.** Плитки со своей раскладкой (`Clock`, `WxLook`, `Buttons`, `Messages`, `Nav`, `Themes`, `Player`, циферблаты) и общий движок плиток с показателями (`SizeProfile.profileOf`) читают форму, ширину и высоту — с порогами, без перечисления размеров. Сторож — `bricks-core/.../SizeLayoutGoldenTest.kt`: строка на размер, столбец на плитку.
- **Как добавить.**
  - *Размер*: строка в `BrickSize` + строки в `SizeLayoutGoldenTest`; плитки, чьё правило его пропускает, раскладывают его сами.
  - *Плитку*: тип в `BrickTypes.kt` с `SizeRule`, рисунок в `ui/home/bricks`; своя раскладка — функция от формы/ширины/высоты в `bricks-core` + столбец в тесте; значок — `ArtIcon`.
  - *Поведение на размере*: порог в функции плитки (общее для показателей — в `profileOf`).
  - *Набор значков и графиков*: ещё один `BrickArt` в `ui/home/bricks/art/BrickArt.kt` (значки, кольцо, полоса, циферблат; недостающее — из стандартного) + название в `strings_fork_look.xml`; выбор — «Внешний вид → Оформление → Значки и графики» (`AppLook.art`).
- **Два главных показателя.** `BrickSettings.hero2`: ★ «Главный» отмечает до двух; от 4 клеток в ширину оба крупно, два циферблата рядом, если оба — тахометр.
- **Каталог.** `CatalogTab` в `bricks-core/Catalog.kt`: «Стандартные», «Кастомные», «На всю страницу»; вкладка выводится из размеров (`catalogTab`: только 12×6 → «На всю страницу»).
- **Редактор.** Долгое нажатие на стоянке (P или скорость 0): перетаскивание с расталкиванием (`bricks-core/Push.kt`), размеры, настройки, каталог, страницы, шаблоны; на ходу правка закрывается и сохраняется.
- **Хранение.** Prefs `bydmate_bricks` (в бэкапе), `BrickLayoutStore`; JSON раскладки версии 2 (`col,row,w,h`); «Мои шаблоны» — `page_templates_json`; настройки плитки — в её `extra`.
- **Перевод со старых тем.** `RetiredHomes` → `BrickLayoutStore.requestFrontTile` (`front_tile_json`); `Pages.withFrontTile` ставит плитку первой страницей, первое «Готово» записывает раскладку. `GraphiteTile.fromHome` переносит прежние ключи из `bydmate_home`.
- **Данные.** Один адаптер `BrickExtraSources`; доп-источники — только для показанных показателей (`brickShownKeys`); показатели — `fork/metrics`. Ячейки и ошибки модулей — «—», пока сбор не включён.
- **«Приложение»** (бывшая «Карта навигатора»). Виртуальный экран `BYDMateNavTile` на каждую живую плитку; сеанс `fork/navtile/NavTileSession.kt` + плитка `fork/navtile/AppTileSlot.kt`, жесты — `ui/home/bricks/edit/EditGestures.kt` + `bricks-core/TwoFinger.kt`, API автора — `fork/navtile/NavTileAuthor.kt`, решения — `bricks-core/NavMap.kt` (флаги `NavMap.DISPLAY_FLAG_TRIES`); помощник — `fork/navtile/NavTileDaemon.kt`, коды 1001/1002.

## Скины

Схема приложения — это скин (`ui/theme/Skins.kt`) с набором `SkinKit` (`ui/skin/SkinKit.kt`): шрифты, углы, переключатель, карточка, ползунок, кнопки, поля, нижнее меню, фон. Набор по умолчанию — вид автора (Classic). С 5.0.0 тему выбирает переключатель автора (Тёмная/Светлая/Авто): ночью — «Цвета приложения» (`SkinState.selected`), днём — Classic (светлый набор автора) или светлая схема (`SkinState.selectedLight`, `ui/skin/LightSkins.kt`); `SkinState.schemeFor(dark)`. Как добавить скин — [`docs/fork/skins.md`](docs/fork/skins.md).

- **Схемы Graphite** (`graphiteSkinId` = `graphite_<схема>`, `Skins.GRAPHITE_SCHEMES`): свой набор (`ui/skin/GraphiteSkin.kt`, `GraphiteSkinParts.kt`, меню `ui/graphite/GraphiteMenu.kt`). Палитра Graphite есть у каждой схемы (`Skin.grPalette`).
- **«Оформление»** (`ui/skin/AppLook.kt`; ключи `graphite_material`, `graphite_relief`, `graphite_edges25d`, `graphite_font` в `bydmate_home`): шрифт — через `Skin.live()`, материал, рельеф и края — слой `surfaceLook` поверх карточки (`SkinCardSurface.kt`). Перенос — `SkinState.schemeMove` (флаг `schemes_as_skins` в `bydmate_skin`).
- **Не меняется скином:** окна поверх других приложений и плавающий виджет — раздел `[skip]` в `tools/skin-imports.list`; ретро-стойки — в `SkinNeutralTheme`.
- **В файлах автора:** импорты `Card`, `Switch`, `Slider`, `HorizontalDivider`, `AlertDialog`, `NavigationBar`, `NavigationBarItem`, `Button`, `OutlinedButton`, `TextButton`, `FilterChip`, `Checkbox`, `RadioButton`, `OutlinedTextField`, `Text`, `RoundedCornerShape` идут из `ui.skin`; фон — `.skinBackground()`; пять ручных правок `// fork: skin`: геттеры `RULE_CARD_SHAPE` и `FIELD_SHAPE`, `com.bydmate.app.ui.skin.FilterChip(` в `DashboardScreen.kt` и `DashboardDialogs.kt`, `SocGreen` в `ui/theme/Color.kt`.
- **Цвета автора (5.0.0).** Экраны автора читают `BydTheme.colors` (`LocalBydColors`). `BYDMateTheme` отдаёт туда набор схемы через один переходник `ui/theme/SkinBydColors.kt` (`skinBydColors`, `SkinPalette.toBydColors`). Старые имена цветов (`NavyDark`, `AccentGreen`, …) для кода форка — `ui/theme/SkinTokens.kt`, читают `SkinState.palette`.
- **Инструменты.** `tools/skin-imports.sh --apply` возвращает импорты и фон, `--check` проверяет; `SkinImportsTest` падает, если файл автора не попал в список (`tools/skin-author-files.txt`).

## Как устроен форк: устойчивость к изменениям автора

Главное правило: **новый код лежит в новых файлах, а в файлах автора — только короткие вызовы**, помеченные `// fork:` (в XML — `<!-- fork … -->`). Найти их:

```bash
git grep -n "fork" -- app/src/main/kotlin | grep -v "/fork/\|/demo/\|/ui/home/"
```

Свой код — в `fork/`, `demo/`, `ui/home/`, `ui/skin/`, `bricks-core` и в файлах `*Block.kt` / `*Section.kt` настроек; свои строки — `strings_fork_*.xml` и другие свои `strings_*.xml` (авторский `strings.xml` не трогается). Демо подменяет источники в DI (`DemoBindings`, `DemoAwareParsReader`). Новые методы интерфейсов автора — с реализацией по умолчанию. Релиз — свой `fork-release.yml`.

### Где возможен конфликт: правки в файлах автора

При конфликте ищи в файле метку `fork`. `tools/fork-marks.sh` выводит изменения без метки — запускать перед релизом и после слияния с автором. «скины» в таблице — импорты из `ui.skin`, «фон» — `skinBackground()`.

| Файл автора | Что меняет форк |
|---|---|
| `gradle.properties` | `org.gradle.caching`, `org.gradle.parallel`, `org.gradle.configuration-cache` |
| `app/build.gradle.kts` | версии форка (конфликт при каждом релизе автора); тесты в UTC; `robolectric.dependency.repo.url`; `:bricks-core`; `FID_RECORDER_ENABLED`; `forkReleaseNotes` для «Что нового» |
| `buildSrc/.../docs/GenerateInAppDocsTask.kt` | `forkReleaseNotes`: наши `release-notes/v*.md` (`ForkReleaseNotes.kt`) перед CHANGELOG автора в «Что нового» |
| `BYDMateApp.kt` | `SkinState.init`, `HomeStyleState.init`, `DisplayInfo.init`, `HudCustomIcons.init`, `LedgerBackup.provider`, `ForkHistoryBackupStartup.init`, `ledgerLiveWatcher`, `CellsStartup.start(this)` |
| `ui/theme/Theme.kt` | `skinBydColors` (схема → `LocalBydColors`, Material), `SkinState.dark`; `skinTypography`, `skinShapes`, `LocalUserFontScale`; `BydTheme.polish` из палитры схемы (`skinPolishColors`) |
| `ui/settings/SettingsScreen.kt` | разделы `MY_CAR`, `LEDGER`, `ALERTS`; `ConsumeSettingsSection`; кнопка пожертвований скрыта; скины, фон |
| `ui/settings/SettingsSearchIndex.kt` | `SettingsSection.MY_CAR`, `LEDGER`, `ALERTS` |
| `ui/settings/SettingsHelpAbout.kt` | `ForkNightlyToggleRow`, `ForkUpdateReadyRows`, `ForkAboutLinks` (без «©»), `ForkHelpAboutBlocks` (демо, скриншот); пожертвования скрыты; скины |
| `ui/settings/SettingsAppearance.kt` | `ForkAppearanceBlocks()` (главная, погода, цвета, «Оформление»); скины |
| `ui/settings/SettingsDataServices.kt` | `TripExportBlock()`; скины |
| `ui/settings/SettingsStatusMonitor.kt` | `NetworkDiagRow()`; скины |
| `settings.gradle.kts` | `include(":bricks-core")` |
| `README.md` | строка о погоде в «Данные и сеть» |
| `data/backup/BackupManager.kt` | `fork_ledger.db`, истории `ForkHistoryBackup` (`fork_cells.db`, `fork_air.db`, `fork_range_compare.csv`), настройки форка (`bydmate_bricks`, `bydmate_skin`, `bydmate_home` — тема, «Оформление», выученный расход; `bydmate_fork_cells`, `bydmate_air`, `bydmate_drl`, `bydmate_weather_location`, `bydmate_widget_music` — панель плеера, `bydmate_youtube_app`, `bydmate_look_snapshots` — снимки вида, `bydmate_scenario_library` — добавленное из библиотеки), имена `bydmate_fork_backup_*` |
| `data/backup/AutoBackupRunner.kt` | автокопии `bydmate_fork_backup_auto_*` |
| `ui/settings/SettingsAppVoice.kt` | скины |
| `ui/navigation/AppNavigation.kt` | `ForkHome`, `hidesBottomBar` (прячет и боковую панель автора), `DONATION_PROMPT`, `ForkUpdateGate()`, `ConsumeForkTab`; скины; `skinRailCard` (боковая панель — карточка схемы, как у плиток); `railKey` (залитый пункт меню на светлых схемах) |
| `di/AppModule.kt` | демо-подмены; `screenOn` |
| `di/NativeModule.kt` | `DemoAwareParsReader` |
| `service/TrackingService.kt` | `AlertWatcher.start`/`stop` |
| `service/UpdateChecker.kt` | `ForkConfig.UPDATE_REPO`, `nightly_enabled`, `ReleasePicker` |
| `ui/settings/SettingsViewModel.kt` | `nightlyUpdates`; `FID_RECORDER_ENABLED`; поле «Объём бака» следит за значением (его пишут и «Мой автомобиль», и учёт) |
| `res/xml/file_paths.xml` | `update_apks` |
| `ui/settings/DiagnosticDumpWriter.kt` | `DisplayInfo.lines()`, `LiveTripDiagnostics.lines()` |
| `data/autoservice/AdbOnDeviceClient.kt` | `screencap()` |
| `data/automation/AutomationEngine.kt` | «Голос с запросом»: `fireVoiceRule(…, query)` подставляет запрос (без голоса — пример), не срабатывает по опросу |
| `data/local/EnergyDataReader.kt` | кеш `isAvailable()` |
| `data/nativestack/FidMap.kt` | `engineRpmGb` в `hybrid` (`Engine.ENGINE_SPEED_GB`) |
| `data/nativestack/NativeParsReader.kt` | обороты ДВС: `engineRpmGb`, когда авторский fid отдаёт 8191 |
| `ui/widget/WidgetController.kt` | `throttleLatest`; `WithSantaHat`; `widgetRangeSlots` (запас хода: машина или прогноз); `WidgetMusicPanel.follow/stop` (панель плеера) |
| `ui/widget/FloatingWidgetView.kt` | без тени при неполной непрозрачности; `WidgetMusicPanel.publishEdge` (панель плеера повторяет рамку карточки) |
| `test/.../OdometerConsumptionBufferTest.kt` | тест: окно читается один раз без новых строк |
| `hud/HudPushLoop.kt` | `HudCustomIcons.pickIcon` |
| `hud/HudCheck.kt` | свой значок первым |
| `ui/settings/SettingsWidgetDisplay.kt` | `HudCustomIconsSwitch()`, `WidgetSantaHatSwitch`, `WidgetRangeSourceRow`; скины |
| `data/loop/SharedAdaptiveLoop.kt` | `screenOn`, `nextInterval()` |
| `test/.../SettingsViewModelTest.kt` | эталон лога без строк форка |
| `test/.../ThemeColorGuardTest.kt` | проверяет только файлы автора (`ForkAuthorFiles.kt`) |
| `test/.../SettingsSearchIndexTest.kt` | + три раздела форка |
| `test/.../CarAuditBatch1CoreTest.kt` | ожидание условия не короче 15 с (медленный CI) |
| `test/.../AutomationEngineVoiceFireTest.kt` | ожидание ответов моков через `CountDownLatch` (гонка на CI) |
| `test/.../LogDownloadServerTest.kt` | закрытый порт ждётся до 5 с (JDK закрывает его не сразу) |
| `test/.../NativeParsReaderHybridTest.kt` | двенадцать гибридных fid, запасные обороты ДВС |
| `test/.../NativeParsReaderHybridTangTest.kt` | обороты ДВС ищутся по имени: `engineRpmGb` теперь последний fid 1012 |
| `test/.../HybridProbeDiagnosticsTest.kt` | в гибридной таблице на один fid больше (`engineRpmGb`) |
| `test/.../TenX03DbBatchCostHistoryBenchTest.kt` | ждёт отписку перед остановкой пула базы (гонка при полном прогоне) |
| `ui/automation/AutomationScreen.kt` | скины, фон; кнопка и окно «Библиотека» |
| `ui/charges/ChargesScreen.kt` | скины, фон |
| `ui/dashboard/DashboardScreen.kt` | скины, фон; `FilterChip` с полным именем |
| `ui/debug/AgentChatScreen.kt` | скины, фон |
| `ui/tech/TechPanelScreen.kt` | скины, фон; `BatteryChoice::show` в `onOpenCells`, `BatteryCheckHost(onAuthorCells)`, `motorsCardState` |
| `ui/trips/TripTemperatureScreen.kt` | скины, фон |
| `ui/trips/TripsScreen.kt` | скины, фон |
| `ui/welcome/WelcomeScreen.kt` | скины, фон |
| `ui/components/AppAlertDialog.kt` | скины |
| `ui/settings/DonateDialog.kt` | скины |
| `ui/settings/ManualRangeTableDialog.kt` | скины |
| `ui/settings/SettingRows.kt` | скины |
| `ui/settings/SettingRows.kt` | `SettingChipColumn` |
| `ui/settings/SettingsBatteryIntegrations.kt` | скины |
| `ui/settings/SettingsService.kt` | `isOriginalArchive`, `BatteryCheckBlock()`; скины |
| `helper/HelperDaemon.kt` | `CellTapDaemon`, коды 0x00F0C001..0x00F0C00F |
| `helper/HelperDaemon.kt` | `NavTileDaemon`, `TX_NAVTILE_*` |
| `helper/HelperBinderProtocol.kt` | `TX_NAVTILE_SET_SURFACE`, `TX_NAVTILE_TOUCH` |
| `data/vehicle/HelperClient.kt` | `navTileSetSurface`, `navTileTouch` |
| `BYDMateApp.kt` | `NavTileSession.startup(this)` |
| `helper/ClusterDisplayDaemon.kt` | причина `SecurityException` в журнале |
| `helper/HelperBroadcastRegistration.kt` | `NavTileDaemon.onClientDied()` |
| `data/vehicle/HelperBootstrap.kt` | `HelperReinstall` |
| `data/nativestack/VehicleKindMonitor.kt` | `VehicleKindSeed` |
| `BYDMateApp.kt` | `VehicleKindSeed.init(this)` |
| `BYDMateApp.kt` | `AirTrackRecorder.start(this)`, `CoolantNow.start(this)` |
| `ui/automation/AutomationCatalog.kt` | `AIR_TRIGGER_PARAMS` (условия PM2.5), `PowertrainTriggers.TRIGGER_PARAMS` (режим EV/HEV, ОЖ), `PARKED_TRIGGER_PARAMS` («Стоим, мин») |
| `data/automation/AutomationParamEval.kt` | `ForkConditions.value` (PM2.5, режим EV/HEV, ОЖ, «Стоим, мин») |
| `ui/automation/AutomationViewModel.kt` | `AirRuleTemplates.insertOnce` (шаблоны PM2.5), `DrlRuleTemplates.insertOnce` (шаблоны ДХО); тексты ошибок «Голоса с запросом», проверка с примером запроса |
| `test/.../AutomationI18nGoldenTest.kt` | эталон — только условия автора (без PM2.5, режима EV/HEV, ОЖ и «Стоим, мин») |
| `ui/settings/SettingsService.kt` | `FidScanBlock()` |
| `helper/push/FidRecorder.kt` | `FidRawTap` |
| `data/push/FidRecorderReceiver.kt` | `FID_RECORDER_ENABLED` (запись в релизе) |
| `test/.../FidRecorderReceiverGateTest.kt` | тест флага `FID_RECORDER_ENABLED` |
| `ui/settings/SetupPresetDialogs.kt` | скины |
| `ui/settings/SettingsSplit.kt` | скины |
| `ui/settings/UpdateDialog.kt` | скины |
| `ui/settings/TariffPeriodsScreen.kt` | скины, фон |
| `ui/automation/*` | скины: `AutomationActionControls`, `AutomationActionRow`, `AutomationCallNavControls`, `AutomationJournalDialog`, `AutomationPickers`, `AutomationShareDialogs`, `AutomationShared`, `AutomationSplitControls` |
| `ui/automation/AutomationEditorDialog.kt` | скины; `FIELD_SHAPE`; список условий через `PowertrainTriggers.visible`; «Голос с запросом»: `ProvideVoiceQuery`, значок, название, поля условия; блок «🎤 запрос» сам в новых действиях (`prefillNewAction`, `prefillOnTriggerAdded`) |
| `ui/automation/AutomationConstraintRow.kt` | скины; список условий «Только если» / «Ждать условие» через `PowertrainTriggers.visible` |
| `ui/automation/AutomationRuleList.kt` | скины; `RULE_CARD_SHAPE` |
| `ui/charges/ChargeEditDialog.kt` | скины |
| `ui/components/*` | скины: `AdbVerdictDialog`, `AppLaunchPicker`, `BydPolish`, `Components`, `HelpHint`; `bydGlassSurface` в схемах кроме «Классики» — карточка схемы (`skinGlassSurface`) |
| `ui/dashboard/DashboardCards.kt` | скины |
| `ui/dashboard/DashboardDialogs.kt` | скины; `FilterChip` с полным именем |
| `ui/debug/VoiceJournalScreen.kt` | скины |
| `ui/places/*` | скины: `PlaceEditDialog`, `PlacesInline` |
| `ui/restore/PostRestoreDialog.kt` | скины |
| `README.md`, `README.en.md`, `README.zh.md` | без значка, ссылки и раздела «Поддержать проект» (и строки о нём в «Диагностике»); `SUPPORT.md`, `docs/donations/*`, `.github/FUNDING.yml` удалены, в `.github/ISSUE_TEMPLATE/config.yml` нет ссылки на донаты. При слиянии с автором оставлять нашу версию |
| `.github/workflows/ci.yml` | только ручной запуск; проверки релиза — в `fork-release.yml` (тесты, lint, detekt, затем APK). Все проверки перед слиянием — локально (экономия минут GitHub) |
| `ui/tech/DtcScanDialog.kt` | строка поддержки только при `ForkConfig.DONATIONS` (выключено) |
| `ui/tech/*` | скины: `BatteryCellsDialog`, `DtcEraseDialog`, `DtcScanDialog`, `DtcSupportLine`, `EcuFirmwareDialog`, `TechDtcCard`, `TechPanelCards`, `TechTyres`, `TyreIdsDialog`; `CoolantTempRow()` |
| `ui/trips/*` | скины: `TripDetailDialog`, `TripScrubUi` |
| `res/values/themes.xml` | `fork_window_background` |
| `.gitignore` | `/tmp/` |
| `AndroidManifest.xml` | `<queries>` для `app.yamusic.car` |
| `agent/AgentTools.kt` | `YamusicCarInvalid`; `YoutubeQueryEmpty`; «ютуб» по настройке «Приложение для YouTube», псевдонимы StreamTube |
| `data/automation/ActionDispatcher.kt` | `"yamusic_car"` → `dispatchYamusicCar`; `"youtube"` → `dispatchStreamTube`, в метке запуска только длина запроса |
| `data/automation/ActionDispatcher.kt` | `seatHeatDriverState(live)` |
| `data/automation/ActionDispatcher.kt` | `seatHeatPassengerState(live)` |
| `data/automation/ActionDispatcher.kt` | вентиляция сидений: состояние с dev=1023 (`FrontSeatVentState`), `seatVentDriverState` / `seatVentPassengerState` |
| `data/automation/ActionDispatcher.kt` | задние сиденья в плитке: `rearSeatHeatSides()`, `rearSeatHeatLevel(seat)` |
| `data/vehicle/VehicleApi.kt` | `rearSeatHeatLevel(seat)` (чтение уровня обогрева задних) |
| `data/vehicle/VehicleApiImpl.kt` | `rearSeatHeatLevel` → `RearSeatHeatChannel.level` |
| `data/vehicle/RearSeatHeat.kt` | `RearSeatHeatChannel.level(seat)` (текущий уровень) |
| `data/nativestack/FidCatalogManager.kt` | символы `FrontSeatVentState` в каталоге |
| `data/automation/RuleDraftValidator.kt` | проверка `"yamusic_car"`; ошибки и проверка «Голоса с запросом» (`VoiceQueryValidation`), пустой запрос `"youtube"` |
| `data/automation/RuleJournal.kt` | «Я.Музыка Car» без ID |
| `data/automation/RuleShare.kt` | `"yamusic_car"` как есть; условие `voice_query`; `{query}` в ссылке переживает экспорт (`VoiceQueryShare`) |
| `ui/automation/AutomationActionRow.kt` | `YamusicCarActionControls`; `YoutubeActionControls` |
| `ui/automation/AutomationPickers.kt` | плитка «Я.Музыка Car»; плитка «YouTube»; пункт условия «Голос с запросом» |
| `ui/automation/RuleImportSummary.kt` | `yamusicCarDetail`; условие «Голос с запросом» в предпросмотре; `{query}` в тексте — «🎤 запрос» |
| `ui/automation/RuleText.kt` | `yamusicCarLine`; текст условия «Голос с запросом», `YoutubeQueryEmpty`; строка «YouTube» и ссылка с «🎤 запрос» вместо `{query}` |
| `ui/automation/AutomationActionControls.kt` | поле адреса — `QueryTokenField` (блок «🎤 запрос») |
| `ui/automation/AutomationConstraintsLogic.kt` | `voice_query` — мгновенное событие |
| `agent/AgentAutomationV3.kt` | тексты ошибок «Голоса с запросом» |
| `data/camera/CameraStateMonitor.kt` | StreamTube в списке YouTube-приложений |
| `data/local/entity/RuleEntity.kt` | `TriggerDef.example` (пример запроса) |
| `ui/settings/SettingsAssistant.kt` | `YoutubeAppBlock()` |
| `voice/VoiceAutomationResolver.kt` | `enabledRules()` для «Голоса с запросом» |
| `voice/VoiceController.kt` | «Голос с запросом» после встроенного разбора; запуск с запросом без озвучки («🎤 запрос» в окне) |
| тест автора `BackupManagerRestoreTest` | восстановление `bydmate_youtube_app` |
| `data/trips/TripRecorder.kt` | `HybridEnergy.plausibleGain` |
| `ui/trips/TripDetailDialog.kt` | `tripTankRow` |
| `data/local/HistoryImporter.kt` | `resolveEnergy`: прирост заряда PHEV (`HybridEnergy.plausibleGain`) |
| `domain/cost/CostCalculator.kt` | `HybridEnergy.billableKwh` |
| `data/trips/TripCounterMath.kt` | `billableKwh` |
| `data/repository/SettingsRepository.kt` | честный запас хода: ключ `battery_reserve_pct` (резерв ВВБ, по умолчанию 18 %) и его чтение |
| `diagnostics/LogRecorder.kt` | теги `NavTile` и `NavA11yFeed` в фильтре записи журнала |
| `ui/components/QrCode.kt`, `ui/settings/CurrencyPicker.kt`, `ui/settings/SettingsAssistant.kt`, `ui/settings/SettingsAssistantConnection.kt`, `ui/settings/SettingsAssistantSubpages.kt`, `ui/setup/AssistantSetupScreen.kt`, `ui/setup/ButtonLearnPanel.kt`, `ui/setup/KeyEntryPanel.kt`, `ui/setup/RecognitionPanel.kt`, `ui/setup/SetupComponents.kt`, `ui/setup/TestPanel.kt`, `ui/setup/VoiceChooser.kt` | скины: элементы из `ui.skin` вместо Material |
| тесты автора `AutoBackupRunnerTest`, `BackupManagerExportTest`, `BackupManagerRestoreTest`, `HelperBootstrapTest`, `HelperBinderProtocolTest` | проверки правок форка: своё имя резервной копии и её ротация, перезапуск помощника на новую установку, коды команд «Карты навигатора» 1001/1002 |

### Что форк добавил своими файлами

Этих файлов у автора нет, при слиянии они не конфликтуют. Строки — свои `res/values*/strings_*.xml`.

| Область | Файлы и пакеты |
|---|---|
| Главные и «Моя панель» | `ui/home/*` (в том числе `graphite`, `layers`, `kenwood`, `onkyo`, `common`, `bricks`), `bricks-core/*`, `fork/bricks/*`, `fork/navtile/*`, `fork/startup/*`, `fork/weather`, `fork/metrics/*`, `fork/helper/HelperReinstall.kt` |
| Картинки и шрифты | `cassette_*.webp`, `gr_ic_*.xml`, `gr_*.webp`, `res/font/{caveat,gr_inter,gr_rajdhani,skin_*}.ttf`, `assets/licenses/*`, `tools/graphite/*` |
| Скины | `ui/theme/Skins.kt`, `ui/theme/SkinBydColors.kt`, `ui/theme/SkinTokens.kt`, `ui/skin/*`, `tools/skin-imports.*`, `tools/skin-author-files.txt` |
| Запас хода, топливо, деньги | `fork/range/*`, `fork/tank/*`, `fork/ledger/*`, `fork/hybrid/*`, `app/schemas/…LedgerDatabase/*.json` |
| Диагностика | `fork/cells/*`, `fork/fidprobe/*`, `fork/fidscan/*`, `fork/alerts/*`, `fork/nav/ForkNavRequest.kt`, `app/schemas/…CellsDatabase/1.json` |
| Поездки, обновления, HUD, автоматизация | `fork/trips/*`, `fork/update/*`, `fork/hud/*`, `assets/navi_fork/*`, `tools/hud-icons/*`, `fork/automation/YamusicCar*.kt`, `fork/automation/PowertrainTriggers.kt`, `ui/automation/YamusicCarActionControls.kt`, `fork/voicequery/*`, `fork/automation/StreamTube.kt`, `fork/automation/YoutubeAppPrefs.kt`, `fork/automation/ui/YoutubeActionControls.kt`, `fork/automation/AppVersion.kt`, `fork/automation/ui/MinVersionNote.kt`, `ui/settings/YoutubeAppBlock.kt` |
| Прочее | `fork/ForkConfig.kt`, `fork/DisplayInfo.kt`, `fork/DriveModeSupport.kt`, `fork/ScreenshotTaker.kt`, `fork/widget/*`, `demo/*`, блоки и разделы настроек `ui/settings/*Block.kt`, `*Section.kt`, `*Switch.kt` форка |
| Сборка, релиз, инструменты | `.github/workflows/fork-release.yml`, `release-notes/*`, `tools/fork-marks.sh`, `tools/webp.sh`, `tools/SamePixels.java` |
| Тесты | `app/src/test/…` в тех же пакетах, тесты `bricks-core` |

### Как пересверить

После слияния с автором или перед релизом:

```bash
MB=$(git merge-base main upstream/main)
git rev-list --count $MB..main                                         # коммиты форка
git diff --name-status $MB main | awk '{print $1}' | sort | uniq -c   # A — свои, M — файлы автора, D — удалённые
git diff --name-status $MB main | awk '$1=="M"{print $2}'             # должен совпасть с таблицей правок
git diff --numstat --diff-filter=M $MB main                            # строки в файлах автора
tools/fork-marks.sh                                                    # правки без метки fork
```

Появился файл `M`, которого нет в таблице, — добавь строку; пропал — убери.

## Как забирать изменения автора

```bash
git checkout main && git fetch upstream && git merge upstream/main
tools/fork-marks.sh
tools/skin-imports.sh --apply && tools/skin-imports.sh --check
```

- **Импорты скина.** При конфликте в блоке импортов файла из `tools/skin-imports.list` возьми сторону автора и снова выполни `--apply` и `--check`. Пять ручных правок `// fork: skin` (см. «Скины») скрипт не восстанавливает — переноси вручную.
- **`app/build.gradle.kts`** конфликтует при каждом релизе автора: оставь номер автора и добавь номер сборки форка.
- **Остальное** — по таблице правок: правка форка обычно одна строка с меткой `fork`.
- **Проверка:** `./gradlew :app:detekt :app:lintDebug :app:testDebugUnitTest`.

Remote `upstream` настроен только на чтение (push URL — `DISABLED`).

## Версии

- **`versionName`** — версия автора плюс номер сборки форка: `4.4.1.1`, `4.4.1.2`, …; после релиза автора 4.4.2 — `4.4.2.1`.
- **`versionCode`** — код автора × 100 плюс номер сборки (0–99): `53209` = 532 × 100 + 9. Так код форка выше кода официальной сборки той же версии и любой прежней сборки форка (до 4.7.1.9 включительно множитель был × 10: `5329`). Назад на × 10 переходить нельзя — это было бы понижение версии.

Версии сравниваются по числам через точку: `4.4.1.1` новее `4.4.1`.

## Релиз

1. Подними `versionName` и `versionCode` в `app/build.gradle.kts`.
2. Напиши `release-notes/v<версия>.md`: по-русски, для водителя — что изменилось и нужно ли что-то сделать. Без файла CI не выпустит релиз; текст станет описанием релиза.
3. Закоммить в `main`, поставь и отправь тег: `git tag -a v<версия> -m "BYDMate <версия> (fork)"`, `git push origin v<версия>`.
4. Workflow **Fork release APK** соберёт подписанный APK и создаст релиз на [Releases](https://github.com/bolatbekb/BYDMate/releases); релизы старше двух недель (кроме Latest) удаляются, описания остаются в `release-notes/`.

**Nightly.** Файл-маркер `release-notes/v<версия>.prerelease` помечает релиз как `prerelease`: он не попадает в `/releases/latest` и приходит только тем, кто включил тестовые сборки. Без маркера — обычный latest.

Сборка идёт на push в `main` (APK в Artifacts, 7 дней), на тег `v…` (плюс релиз) и вручную. Тег не совпадает с `versionName` — сборка останавливается. Тесты CI гоняет только на pull request. Чек-лист мейнтейнера — [`docs/fork/releasing.md`](docs/fork/releasing.md).

### Ключ подписи

- Локально: `~/.android-keys/bydmate-fork.jks` и `~/.android-keys/bydmate-fork.properties`, подключаются через `keystore.properties` (в `.gitignore`).
- В CI — секреты `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
- Терять ключ нельзя: APK с другим ключом не встанет поверх, придётся удалять приложение с данными.

## Переход с официальной версии и обратно

Форк подписан другим ключом, поэтому официальную версию нужно удалить вместе с данными. Данные переносятся бэкапом:

1. В официальной версии: Настройки → Сервис и данные → **Сохранить конфигурацию**, отметь все пункты, включая «Ключи и токены». Файл `bydmate_backup_….zip` ляжет в «Загрузки».
2. Удали официальную версию, установи APK форка, пройди мастер первого запуска.
3. Настройки → Сервис и данные → **Выбрать файл** → бэкап → «Восстановить».
4. Подтверди «Разрешить отладку по USB?»: у новой установки другой ключ ADB.

Обратно — так же. Поездки, зарядки, точки маршрутов, валюта и тарифы переносятся полностью: схему базы автора форк не меняет.

## Известные особенности

- **Бэкап в демо-режиме** работает с реальной базой (`bydmate.db`), не с `bydmate_demo.db`.
- **Тесты** идут в UTC (`test.systemProperty("user.timezone", "UTC")`), иначе `TelegramReportBuilderTest` падает в другом поясе.
- **Официальный APK** собран только под arm64; на x86_64-эмуляторе работает через трансляцию ARM.
- **Голосовые модели и словарь ударений** скачиваются с релизов автора (`TtsVoiceCatalog`, `TtsModelManager`).

## Сторонние материалы

Фотографии кассет на ретро-экранах (`res/drawable-nodpi/cassette_*`; полный текст: `app/src/main/assets/licenses/cassettes.md`):

- tdk_sa60.png (+ _hubL/_hubR): "Compact Cassette - TDK SA 60.JPG" by Andrey Korzun, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0), source: https://commons.wikimedia.org/wiki/File:Compact_Cassette_-_TDK_SA_60.JPG — cropped, perspective-corrected, handwriting removed by BYDMate fork.
- tdk_arx90.png (+ _hubL/_hubR): "Compact Cassette - TDK AR-X90.JPG" by Andrey Korzun, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0), source: https://commons.wikimedia.org/wiki/File:Compact_Cassette_-_TDK_AR-X90.JPG — cropped, perspective-corrected, handwriting removed by BYDMate fork.
- tdk_d60.png (+ _hubL/_hubR): "TDK D 1985 euro market 01.jpg" by Retired electrician, [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/), source: https://commons.wikimedia.org/wiki/File:TDK_D_1985_euro_market_01.jpg — cropped, perspective-corrected by BYDMate fork (no handwriting on this shell; window-frame ribs retouched out of the hub discs).
- tdk_d46.png (+ _hubL/_hubR): "TDK D46 audio cassette.jpg" by Hannes Grobe/AWI, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0), source: https://commons.wikimedia.org/wiki/File:TDK_D46_audio_cassette.jpg — cropped, perspective-corrected by BYDMate fork (no handwriting on this shell; window-frame ribs retouched out of the hub discs).
- res/font/caveat.ttf: шрифт Caveat © 2014 The Caveat Project Authors (https://github.com/googlefonts/caveat), [SIL Open Font License 1.1](https://openfontlicense.org), источник: https://github.com/google/fonts/tree/main/ofl/caveat; текст лицензии: `app/src/main/assets/licenses/caveat-OFL.txt`.
