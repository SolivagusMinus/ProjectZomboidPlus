# Задание для чата с доступом к папке Project Zomboid

Ты продолжаешь работу над личным модом **Project Zomboid Plus** для Build 42. Мод нигде не публикуется, делается для себя. У тебя есть доступ к установленной игре, у прошлого чата его не было. Поэтому всё в коде, что помечено как «догадка» или «проверить», теперь нужно сверить с настоящими файлами игры.

## Репозиторий
- `https://github.com/SolivagusMinus/ProjectZomboidPlus`, ветка **`ccr-920f99ca-inmjrr`**.
- Планы: `docs/PLAN.md` (общий), `docs/COMBAT_GORE.md` (боевка и gore).
- `mod/ProjectZomboidPlus/` — Lua-мод (структура B42: `42/mod.info`, `42/media/lua/...`, `common/`).
  - `shared/PZPlus/PZPlus_Core.lua` — настройки, лог, `PZPlus.detectEngine()`.
  - `client/PZPlus/PZPlus_EngineCheck.lua` — пишет в консоль, включён ли патч движка.
  - `client/PZPlus/PZPlus_ChargeProbe.lua` — разведка G0: время нажатия и отпускания ЛКМ, момент ванильного удара, урон, зона попадания, оверлей.
- `engine/` — Java-агент `pzplus-agent.jar` (Gradle, ASM, байткод Java 17). Подключается строкой `-javaagent:<путь>` в `vmArgs` файла `ProjectZomboid64.json`.
  - `LuaBridgePatch`: в `zombie/Lua/LuaManager$Exposer.exposeAll()V` перед каждым `RETURN` вставляет вызов `BridgeInstaller.onExposeAll(this)`. Тот через рефлексию вызывает `setExposed(PZPlusEngine.class)`, и класс становится глобальным `PZPlusEngine` в Lua.
  - `ProbeTransformer`: ничего не меняет, пишет `~/Zomboid/pzplus/engine-report.txt` — методы «интересных» классов и классы с ragdoll/shader/physics/blood и т.п. в имени.
  - `StatusFile`: `~/Zomboid/Lua/pzplus/engine_status.txt` — запасной способ для Lua узнать, что агент загружен.
  - Тесты: `cd engine && ./gradlew build` (4 теста, проходят). Готовый jar: `dist/pzplus-agent.jar`.
- `install/windows/install.ps1` и `uninstall.ps1`: копия игры в `%USERPROFILE%\Games\PZ_Plus`, `steam_appid.txt` (108600), jar, `vmArgs`, мод в `%USERPROFILE%\Zomboid\mods`, ярлык. **Ни разу не запускались.**
- Установщика для Linux пока нет.

## Правила
1. Декомпилированный код игры **не коммитить** и не копировать в репозиторий. Только наш агент, Lua и описания (имена классов, методов и сигнатуры можно).
2. Агент никогда не должен ронять игру: любой патч при несовпадении возвращает `target-not-found`, класс остаётся без изменений. Новые патчи пишем так же.
3. В Lua каждый вызов API игры, в котором не уверены, проверяется (`if Events.X then`, `pcall`).
4. Steam-версию игры не трогать без резервной копии. Основной режим — отдельная копия игры.
5. Коммитить в ветку `ccr-920f99ca-inmjrr`.

---

## Шаг 1. Осмотреть установку игры (ничего не меняя)
Записать результаты в `docs/GAME_FACTS.md`, в репозиторий:
1. Путь к игре и к папке пользователя `Zomboid` (на Windows: `%USERPROFILE%\Zomboid`).
2. Версия игры: начало `Zomboid\console.txt` или экран меню.
3. Версия встроенной Java: файл `jre64\release`, строка `JAVA_VERSION`.
4. Содержимое `ProjectZomboid64.json`: есть ли `vmArgs`, как устроен `classpath`, где лежат классы игры — в jar (`projectzomboid.jar`?) или россыпью в папках `zombie\...`.
5. Есть ли в папке игры `steam_appid.txt`.
6. Структура любого Workshop-мода под B42 (`steamapps\workshop\content\108600\...`): как выглядит `mod.info` и папки `42/` и `common/`. Сравнить с нашим `mod/ProjectZomboidPlus`.

## Шаг 2. Проверить догадки в коде
Классы смотреть через `javap -p -cp <classpath игры> <класс>` (нужен JDK 17+) или Recaf/Vineflower, **только для чтения**. Lua API — поиском по `media\lua` игры.

| Догадка | Где используется | Как проверить |
|---|---|---|
| Класс `zombie.Lua.LuaManager$Exposer` с методом `exposeAll()V` (не static) | `LuaBridgePatch` | `javap -p` |
| У Exposer или его родителя есть `setExposed(Class)` | `BridgeInstaller` | `javap -p` по цепочке родителей |
| Статические методы exposed-класса вызываются из Lua как `PZPlusEngine.isLoaded()` | `PZPlus_Core.lua` | Найти в `media\lua` вызовы вида `ИмяКласса.статическийМетод(` |
| Имена классов в `ProbeTransformer.WATCHED` (IsoPlayer, IsoZombie, IsoGameCharacter, HandWeapon, SwipeStatePlayer, LuaEventManager, Mouse, Shader, ShaderProgram, ClimateManager) | `ProbeTransformer` | `jar tf` / список файлов; исправить список |
| Lua: `isMouseButtonDown(0)`, `getTimestampMs()`, `getFileReader(path, false)` (читает из `Zomboid\Lua\`), `getTextManager():DrawString(UIFont.Small, ...)` | Lua-скрипты | Поиск по `media\lua` игры |
| События `OnWeaponSwing`, `OnWeaponHitCharacter`, `OnHitZombie`, `OnPostUIDraw`, `OnGameStart` и их аргументы | `PZPlus_ChargeProbe.lua` | Поиск по `media\lua` и `LuaEventManager` |
| `mod.info` B42: поля `name, id, description, modversion, versionMin`, обязательна папка `common/` | `mod/` | Сравнить с Workshop-модами |

Всё, что не совпало, исправить в коде, пересобрать (`cd engine && ./gradlew build`), обновить `dist/pzplus-agent.jar`, закоммитить.

## Шаг 3. Установить и запустить
1. Запустить `install\windows\install.ps1` (из корня репозитория: `powershell -ExecutionPolicy Bypass -File install\windows\install.ps1`). Если падает — чинить скрипт. Проверить, что в `ProjectZomboid64.json` копии появился `-javaagent:...` и JSON остался валидным (UTF-8 без BOM).
2. Запустить копию игры ярлыком «PZ Plus» (Steam открыт). Убедиться, что запустилась именно копия, а не Steam-версия.
3. Включить мод, загрузить новую игру (песочница, мало зомби).
4. Проверить:
   - в `Zomboid\console.txt` есть `[PZPlus] agent loaded` и `[PZPlus] engine patch ON ... via bridge`;
   - в `Zomboid\pzplus\agent.log` статус `lua-bridge`;
   - оверлей в углу экрана: `PZ+ ... | engine: ON | LMB ... ms`.
5. Если игра не стартует: убрать `-javaagent` (`uninstall.ps1`), посмотреть `agent.log` и `console.txt`, исправить, повторить.

## Шаг 4. Протокол теста G0 (заряженный удар)
С топором или битой у пары зомби:
1. 5 коротких кликов ЛКМ.
2. 5 удержаний примерно по 0.5 с, 1 с и 2 с.
3. Удары в голову, в торс, по лежачему зомби.
4. То же с прицеливанием (ПКМ) и без него.

Из `console.txt` выписать: срабатывает ли `swing` **до** отпускания (`BEFORE release`) и через сколько мс после нажатия, есть ли урон и зона попадания. Результат записать в `docs/G0_RESULTS.md`.

## Шаг 5. Разобрать отчёт движка
По `Zomboid\pzplus\engine-report.txt` и `javap` найти и описать в `docs/G0_RESULTS.md`:
1. **Цепочку ближней атаки:** где игра решает начать удар по нажатию ЛКМ (вероятно IsoPlayer и/или SwipeStatePlayer). Есть ли живое использование «charge delta» (`AttemptAttack(float)` или похожее).
2. **Где считается урон и отброс** от удара по зомби (Hit, hitConsequences, stagger, knockdown).
3. **Ragdoll:** есть ли в B42 классы ragdoll/physics для зомби и можно ли задать импульс.
4. **Рендер:** где применяются шейдеры, есть ли точка для своего прохода постобработки.
5. **Визуальные повреждения зомби** (`addVisualDamage`, `ZedDmg_*`): как их добавлять из Lua.

## Шаг 6. Первый настоящий патч — ChargeAttackPatch
По результатам шагов 4–5:
- Если ванильный удар стартует при нажатии: патч в найденном месте. Пока ЛКМ держат, удар не начинается, персонаж в состоянии «замах» (переменная анимации `PZP_WindUp`). При отпускании удар запускается, `charge` (0…1) передаётся в Lua и в расчёт урона.
- Оформить как `engine/src/main/java/pzplus/agent/patches/ChargeAttackPatch.java` + регистрация в `Patches.all()` + методы в `PZPlusEngine` (`getCharge()`, `isCharging()`).
- Lua: включить `experimentalChargedDamage`, перевести формулы из `docs/COMBAT_GORE.md` §1.2.
- Тест в игре по протоколу шага 4.

## Дальше
Порядок из `docs/COMBAT_GORE.md` и `docs/PLAN.md`: gore (раны по зонам → куски и взрыв головы → отрубание) → удары по WASD и свои анимации → реакции зомби и ragdoll → скрап-оружие → скрап-броня → визуал (климат-пресеты, постобработка через агент).

## Что вернуть пользователю после шагов 1–5
Коротко:
- что совпало и что пришлось исправить;
- работает ли агент в игре;
- результат G0 (когда срабатывает удар);
- что нашлось про атаку, ragdoll и шейдеры;
- план патча ChargeAttackPatch.
