# Скины BYDMate: справочник разработчика

Пути — от `app/src/main/kotlin/com/bydmate/app/`. Код скинов — код форка; в файлах автора только однострочные хуки `// fork:`.

## 1. Устройство

**Скин = палитра + набор.** `Skin(id, title, palette, kit, gr)` в `ui/theme/Skins.kt`. `SkinPalette` — все цвета: фон, карточки, четыре акцента, текст, сетка графиков, нижнее меню, светофор SOC. `SkinKit(fonts, corners, controls, background)` (`ui/skin/SkinKit.kt`), `controls = SkinControls(switch, card, slider, nav, check)`. `gr` (`GrPalette`) есть только у схем Graphite. Список — `Skins.ALL`.

**Classic — вид автора:** `SkinKit()` ничего не меняет (тест `SkinThemeTest.classicKitIsTheAuthorLook`).

**Экраны автора не правятся:**
- цвета: имена автора в `ui/theme/Color.kt` (`AccentGreen`, `CardSurface`, …) — геттеры от `SkinState.palette`;
- элементы: обёртки в `ui/skin/` с именами и параметрами Material3 (`Card`, `Button`, `Switch`, `Text`, `RoundedCornerShape`, …); `tools/skin-imports.sh` меняет импорт `androidx.compose.material3.Card` на `com.bydmate.app.ui.skin.Card // fork: skin`.

Обёртка берёт `*Look` у чистой look-функции (`SkinControlStyle.kt`, `SkinInputStyle.kt`, `SkinSwitchLooks.kt`, `SkinInputLooks.kt`; тестируются без Compose) и рисует его в `drawWithCache`. `BYDMateTheme` (`ui/theme/Theme.kt`) строит `skinTypography` и `skinShapes` по `remember(kit)`.

**Не скинируются:** окна поверх приложений и плавающий виджет (`[skip]` в `tools/skin-imports.list`, своя `ComposeView`); ретро-стойки (KX, Integra) и «Моя панель» — в `SkinNeutralTheme` (`ui/skin/SkinTheme.kt`: типографика и углы автора, масштаб текста пользователя).

## 2. Схемы

`Skins.ALL = listOf(CLASSIC, COCKPIT, GRAPHITE, VOLT, TELEMETRY, OLED) + GRAPHITE_SCHEMES`; пикер «Цвета приложения» (`ui/settings/SkinPickerBlock.kt`) строит плитки из него.

| Схема | id | Шрифт / цифры, размер | Углы | Карточка | Переключатель | Ползунок | Меню | Флажок | Фон |
|---|---|---|---|---|---|---|---|---|---|
| Classic | `classic` | SYSTEM, 1 | 1 | MATERIAL | MATERIAL | MATERIAL | MATERIAL | MATERIAL | AUTHOR |
| Cockpit | `cockpit` | EXO2 / EXO2, 0,95, свечение | 0 | BRACKETS | HUD | THIN | TOP | SQUARE | GRID |
| Graphite Pro | `graphite` | INTER, 0,97 | 1 | OUTLINED | IOS | MATERIAL | DOT | MATERIAL | AUTHOR |
| Volt | `volt` | MANROPE, 0,97, свечение | 1,5 | GLASS | GLOW | GLOW | DOCK | MATERIAL | NEON |
| Telemetry | `telemetry` | ROBOTO_CONDENSED / RAJDHANI, 1 | 0,5 | STRIPE | SQUARE | GRADIENT | UNDERLINE | SQUARE | CARBON |
| OLED | `oled` | INTER, 0,97 | 1 | BORDER_ONLY | OUTLINE | MATERIAL | OUTLINE | MATERIAL | AUTHOR |
| Soft, Dark, Edge, Mocha, Hub, One, Code, DiLink | `graphite_<id>` | по «Оформлению» | ≈1,42 | GRAPHITE | GRAPHITE | THIN | GRAPHITE | MATERIAL | GRAPHITE |

Не заняты: `CornerStyle.CUT`, `CardStyle.FLAT`, `SwitchStyle.PILL`, `SliderStyle.SEGMENTED`, `NavStyle.CUT`, `BackgroundStyle.GLOW`, `SCANLINES`.

**Схемы Graphite** — значения `GrScheme` (`ui/home/graphite/GraphiteLook.kt`). В `ui/skin/GraphiteSkin.kt`: палитра `grToSkinPalette`, набор `graphiteKit(font)`, id `graphiteSkinId(scheme)`, углы `GRAPHITE_CORNER_SCALE`; скин на пару (схема, шрифт) строится один раз (`GraphiteSkinTest.livePalettesAndKitsAreBuiltOnce`). Карточку, фон и переключатель рисует `GraphiteSkinParts.kt`. Остальным схемам палитру Graphite выводит `skinToGrPalette` (`SkinState.grPalette`): плитка «Graphite» и карточки Graphite берут цвета любой схемы.

**Файлы** (`ui/skin/`): шрифты — `SkinFonts.kt`, `SkinNumbers.kt`, `SkinNumberGlow.kt`, `SkinTnum.kt`; углы — `SkinShapes.kt`; карточка — `SkinCard.kt`, `SkinCardMarks.kt`, `SkinGlow.kt` (её стиль задаёт и кнопки, фильтры, поля, разделители, диалоги); `SkinSwitch.kt`, `SkinSlider.kt`, `SkinNavigationBar.kt` + `SkinNavMarks.kt`, `SkinChecks.kt`, `SkinBackground.kt`. Шрифты — `app/src/main/res/font/`, лицензии — `app/src/main/assets/licenses/`.

## 3. «Оформление»

Блок `GraphiteLookBlock` (`ui/settings/HomeStylePickerBlock.kt`) под «Цвета приложения» в «Внешнем виде» (`AppearanceSection.kt`); действует на любую схему. Состояние — `AppLook` (`ui/skin/AppLook.kt`, snapshot-state), загрузка — `AppLook.init` из `HomeStyleState.init`. Хранение — `bydmate_home`:

| Настройка | Значения | Ключ |
|---|---|---|
| Шрифт | `GrFont`: SKIN («По схеме», по умолчанию), INTER, DILINK | `graphite_font` |
| Материал | `GrMaterial`: NONE (по умолчанию), GLASS, FROSTED_GLASS, PIANO_BLACK, METAL, TITANIUM, SAND_FINE, CONCRETE, HONEYCOMB, DARK_WOOD | `graphite_material` |
| Рельеф | `GrRelief`: FLAT (по умолчанию), CONVEX, CONCAVE | `graphite_relief` |
| 2.5D края | Boolean, false | `graphite_edges25d` |

**Шрифт:** `Skin.live()` = `SkinLooks.of(skin, AppLook.font)`. Схема Graphite: «По схеме» и Inter — INTER 0,97, DiLink — SYSTEM с цифрами RAJDHANI (`graphiteFonts`). Другая схема при «По схеме» не меняется, иначе меняется только `kit.fonts`, свечение цифр остаётся.

**Материал, рельеф, края:** схема Graphite рисует их в своей карточке (`LocalGrLook`). Другие стили сохраняют свою карточку, а внешняя карточка окна получает слой `Modifier.surfaceLook` (`ui/home/graphite/GraphiteCard.kt`) в своём цвете (`surfaceFor`, `surfaceLayer` в `ui/skin/SkinCardSurface.kt`). При `GrLook.plain` слоя нет.

## 4. Выбор и хранение

- `SharedPreferences` `"bydmate_skin"`, ключ `skin_id`. `SkinState.init(context)` — один раз в `BYDMateApp.onCreate`; `SkinState.select(context, skin)` пишет id. Неизвестный id → Classic (`Skins.byId`).
- `SkinState.selected` — выбор, `current` = `selected.live()`, `palette`, `grPalette`. Смена живая, без перезапуска.
- `init` один раз переносит старые настройки (`schemeMove`, флаг `schemes_as_skins`); id `graphite_home` (`LEGACY_GRAPHITE_SKIN_ID`) занят.

## 5. Особые случаи

- **SOC:** `SocGreen` = `palette.accentGreen`; `SocYellow`, `SocRed` и `ConsumptionGood/Mid/Bad` — светофор палитры.
- **Цифры:** обёртка `Text` меняет `FontFamily.Monospace` на `fonts.numeric`, если текст без букв (`isNumericOnly`). Rajdhani — от 23 sp (`RAJDHANI_MIN_SIZE`), не жирнее Medium (`RAJDHANI_MAX_WEIGHT`), иначе `numberFallback`. Свечение (`fonts.glow`) — `Shadow` текста.
- **Вложенные карточки:** `LocalSkinCardDepth` → `cardLook(..., nested = true)`; глубина в пределах окна (`LocalSkinCardWindow`).
- **Диалоги:** корневая карточка — `CardLook.inDialog()`; обводка — `dialogHasBorder(style)`.
- **Масштаб текста:** `sizeFactor` × масштаб пользователя → `LocalAppFontScale`; чистый — `LocalUserFontScale` (его берёт `SkinNeutralTheme`).

## 6. Как добавить схему

1. В `ui/theme/Skins.kt`: `val AURORA = Skin("aurora", "Aurora", SkinPalette(...), SkinKit(...))`. Токены палитры — все (`navIndicator` и светофор имеют умолчания).
2. `id` — уникальный, в нижнем регистре; после выпуска не меняется.
3. Добавить в `Skins.ALL` перед `GRAPHITE_SCHEMES`; пикер править не нужно. Новая схема Graphite — новое значение `GrScheme` со своей `GrPalette`.
4. Набор собрать из готовых вариантов (раздел 2). Новый вариант элемента:
   - значение в enum (`ui/skin/SkinKit.kt`);
   - ветка в look-функции (карточка, кнопки, поля — `cardLook`, `buttonLook`, `chipLook`, `fieldLook`, `dividerLook`, `dialogHasBorder`; переключатель — `switchLook`, `SkinSwitchLooks.kt`; меню — `navLook`; флажок — `checkLook`);
   - все `when` по enum без `else`; `NavStyle` — ещё `barModifier`, `keyMark`; `BackgroundStyle` — `skinBackground()`;
   - отрисовка через `drawWithCache` в отдельном файле `ui/skin/`;
   - новый шрифт: `SkinFont`, `skin_*.ttf` в `res/font/`, ветка в `SkinFont.family()`, лицензия OFL в `assets/licenses/` (`SkinThemeTest.fontsAndLicencesAreShipped`).
5. Тесты (`app/src/test/kotlin/com/bydmate/app/ui/skin/`): схема в `SkinThemeTest` (`everyOtherSkinHasTheSpecKit`, `finalPalettes`); новый стиль — `SkinControlStyleTest`, `SkinInputLookTest`, `SkinNavLookTest`, `SkinNumbersTest`, `SkinShapesTest`.
6. Проверки: `./gradlew :app:testDebugUnitTest --tests '*skin*'`, `:app:detekt`, `:app:lintDebug`, `tools/skin-imports.sh --check`, `tools/fork-marks.sh`. Описать схему в `FORK.md`.

## 7. Новые экраны автора

После слияния с автором:
1. `tools/skin-imports.sh --apply` — переписывает импорты файлов из `[imports]` (имена — `SKIN_M3_NAMES`, `SKIN_SHAPE_NAMES` в скрипте), градиент фона из `[background]` — на `.skinBackground()`, обновляет `tools/skin-author-files.txt`.
2. `tools/skin-imports.sh --check` — ловит сырой импорт, полное имя, псевдоним (`as M3Card`) и форму в top-level `val`. Их правят вручную с `// fork: skin`; форма — геттер: `val X get() = RoundedCornerShape(…) // fork: skin, live`.
3. `tools/fork-marks.sh` и сборка.

`SkinImportsTest` падает, если файл автора использует заменяемое имя и не стоит ни в `[imports]`, ни в `[skip]`. Экран под темой приложения — в `[imports]`; окно вне `BYDMateTheme` — в `[skip]`. Новое имя M3: обёртка в `ui/skin/` + строка `SKIN_M3_NAMES`.

## 8. Правила

- Вид Classic, OLED и схем Graphite не менять; его закрепляют тесты.
- Цвета — только токены `ui/theme/Color.kt`; не класть цвет в top-level `val`, `object` или `remember` без ключа-цвета.
- Без `BlurMaskFilter`: свечение — `drawRectGlow` (`SkinGlow.kt`) или `Shadow`. Целевое устройство — головное устройство машины (Snapdragon 778G, Android 12).
- Без аллокаций на кадр: всё в `drawWithCache`.
- Метки `// fork:` — только в файлах автора; проверяет `tools/fork-marks.sh`.
- detekt `TooManyFunctions`: группу новых функций — в новый файл.
- Скин меняет только вид: параметры, нажатия, доступность и размеры касаний — как у M3.
- Названия схем не переводятся; новые строки интерфейса — во всех папках `res/values*`.
- Не писать названия навигатора; тип гибрида — только «PHEV»; логотип — BYDMATE.
