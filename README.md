# GoFishing для Hytale 0.7.7

GoFishing добавляет удочку и сохраняет улов в тетрис-инвентаре GridInventory.

## Установка

1. Скачайте [GoFishing 0.1.1](https://github.com/Vorelas12/gofishing/raw/refs/heads/main/downloads/gofishing-0.1.1%2Bhytale-0.7.7.jar) и [GridInventory 0.1.9 для Hytale 0.7.7](https://github.com/Vorelas12/fishinv/raw/refs/heads/gofishing-integration/downloads/grid-inventory-0.1.9%2Bhytale-0.7.7.jar). Для скачивания GridInventory войдите в GitHub под аккаунтом с доступом к репозиторию `fishinv`.
2. Закройте игру. Уберите прежние JAR GridInventory из `UserData/Mods` и папки `UserData/Saves/<название мира>/mods`, если они там есть. Папку данных инвентаря `Vorelas12_GridInventory` оставьте на месте.
3. Установите оба новых JAR в `UserData/Mods` и включите их в настройках мира. На выделенном сервере используйте его папку `mods/`.
4. Получите удочку командой `/give Tool_Vorelas12_FishingRod`. Для команды нужны права на выдачу предметов.

Если при входе появляется ошибка `GoFishing failed to load`, проверьте в логе, какой JAR GridInventory выбрал сервер. Запись `(0.1.8) does not satisfy '>=0.1.9'` означает, что мир всё ещё видит старую сборку.

## Рыбалка

Возьмите удочку, наведитесь на открытую воду и нажмите ПКМ. Вода должна быть в пределах 12 блоков. Поклёвка наступает через 2,5–5,5 секунды. Когда в чате появится сообщение о поклёвке, нажмите ПКМ ещё раз в течение 3 секунд.

После успешной подсечки речная рыба занимает одну клетку в тетрис-инвентаре. Откройте его командой `/gridinventory`. GridInventory автоматически ищет свободную клетку и при необходимости добавляет страницу. Если подсечь раньше времени или пропустить поклёвку, забросьте удочку снова.

## Сборка

Нужны JDK 25, Bash, curl и GridInventory 0.1.9 для Hytale 0.7.7. Передайте путь к JAR инвентаря в `GRID_INVENTORY_JAR` и запустите `./build.sh`. Серверный SDK скачивается автоматически. Для использования локальной копии задайте `HYTALE_SERVER_JAR`. GoFishing собирается в папке `build/`.
