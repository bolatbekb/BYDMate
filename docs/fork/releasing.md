# Как выпускать релиз и prerelease (форк)

Инструкция для мейнтейнера форка. Идти сверху вниз. Релиз выпускается **только по слову владельца**. Подпись APK и создание GitHub Release делает CI (`.github/workflows/fork-release.yml`), запускаемый пушем тега `v*` — локально подписывать и выкладывать вручную не нужно.

## Коротко: в чём разница release и prerelease

Путь одинаковый (тег `v<ver>` → CI собирает подписанный APK → GitHub Release). Переключатель один — **файл-маркер**:

| Что выпускаем | Файлы в `release-notes/` | Что делает CI |
|---|---|---|
| **Stable** (обычный «latest») | только `v<ver>.md` | обычный Release, предлагается **всем** через авто-обновление |
| **Prerelease** (nightly) | `v<ver>.md` **и** `v<ver>.prerelease` | `gh release create --prerelease`: держится **вне** `/releases/latest`, приходит только тем, у кого включён приём nightly |

`fork-release.yml` проверяет лишь **наличие** файла `v<ver>.prerelease` (содержимое любое). Нет маркера = stable.

## Шаги

1. **Предусловия.** Ветка `main`, рабочее дерево чистое, все нужные коммиты уже влиты. Перед любой сборкой — обычные правила окружения (сборка и эмулятор не одновременно).

2. **Поднять версию** в `app/build.gradle.kts` (строки помечены `// fork`):
   - `versionCode = <авторский versionCode> * 100 + <номер сборки форка>` (например `532 * 100 + 9 = 53209`; номер сборки 0–99), никогда не ниже официальной сборки;
   - `versionName = "<авторская версия>.<номер сборки форка>"` (например `4.7.0.4`).
   - Первый релиз форка на новой базе автора начинается со сборки `.1`. Пока номер сборки ≤ 9 (4-я цифра).

3. **Заметки о релизе** — `release-notes/v<ver>.md`, по-русски, для водителя, сгруппировано по функциям. **Обязательно до тега** — без файла (или пустого) CI падает. Для nightly в заголовке пишем «(nightly)».

4. **Маркер prerelease** (только для nightly) — создать файл `release-notes/v<ver>.prerelease` (можно скопировать прошлый; текст — пояснение, что это nightly). Для stable маркер **не** создаём.

5. **Синхронизировать `FORK.md`** — блок «Сверено с git» (база = `git merge-base HEAD upstream/main`, дата, строка версии) и таблицу правок файлов автора. Пересчёт чисел:
   - коммитов: `git rev-list --count <base>..HEAD` (+1 за коммит самой сверки);
   - файлы: `git diff --name-status <base> HEAD` (A — свои, M — автора, D — удалённые);
   - строки в файлах автора: `git diff --numstat --diff-filter=M <base> HEAD`.
   Новый файл заметок считается как +1 к своим файлам (A).

6. **Проверки форка:**
   - `tools/fork-marks.sh` — должен сказать «every change in an author file is marked». Каждое изменение в файле автора несёт слово `fork` в том же хунке (`// fork: …`, для XML `<!-- fork … -->`); чистое удаление — комментарий-маркер на его месте.
   - После слияния с автором ещё `tools/skin-imports.sh --apply && tools/skin-imports.sh --check`.

7. **Полный прогон тестов** (эмулятор выключен; на тесной по памяти машине гонять по частям, чтобы демон не задохнулся от GC):
   - `./gradlew :bricks-core:test :app:testDebugUnitTest`
   - `./gradlew :app:detekt`
   - `./gradlew :app:lintDebug`
   - `./gradlew :app:assembleRelease` (так же, как соберёт CI)

   Ждём 0 падений. Тесты идут в UTC. Подтверждать `BUILD SUCCESSFUL` по хвосту лога, а не по коду выхода пайпа.

8. **Смоук на эмуляторе** — собрать debug-APK, поставить на `api31_tablet`, запустить, пройтись по основным экранам, проверить логи на краши. (Локальный release-APK не подписан в репозитории — для эмулятора подписывать отладочным ключом или ставить debug-сборку.)

9. **Выпуск:**
   ```
   git add app/build.gradle.kts release-notes/ FORK.md
   git commit -m "chore(release): <ver> (<nightly prerelease | stable>)"
   git push origin main
   git tag -a v<ver> -m "BYDMate <ver>"
   git push origin v<ver>
   ```
   Пуш тега запускает `fork-release.yml`: декодирует ключ подписи из секретов репозитория, собирает **подписанный** release-APK и создаёт **GitHub Release** (APK приложен, заметки из `release-notes/v<ver>.md`, флаг `--prerelease` — если есть маркер).

10. **Проверить результат:**
    ```
    gh run list  --repo bolatbekb/BYDMate --workflow "Fork release APK" --limit 3
    gh release view v<ver> --repo bolatbekb/BYDMate \
      --json tagName,isPrerelease,isDraft,assets
    ```
    Должно быть: `conclusion=success`, релиз с нужным `isPrerelease`, приложен `BYDMate-v<ver>.apk`.
    > `gh` при двух remote может смотреть в upstream — всегда указывать `--repo bolatbekb/BYDMate`.

## Версии-напоминание

`versionCode = авторский × 100 + сборка форка` (с 4.7.1.9 nightly; раньше было `× 10`, назад переходить нельзя). Номер сборки — 0–99. Теги форка — `v<ver>` с 4-й цифрой; `git tag` показывает и авторские `v*` (пришли через слияние).
