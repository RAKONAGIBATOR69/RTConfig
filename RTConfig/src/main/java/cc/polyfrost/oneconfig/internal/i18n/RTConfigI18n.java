package cc.polyfrost.oneconfig.internal.i18n;

import cc.polyfrost.oneconfig.internal.config.Preferences;

import java.util.HashMap;
import java.util.Map;

/**
 * Bilingual EN/RU translation dictionary for RTConfig UI.
 * Keeps canonical English keys intact in serialized JSON configs and search lookups.
 */
public final class RTConfigI18n {
    private static final Map<String, String> EN_TO_RU = new HashMap<>();

    static {
        // Core GUI & Sidebar
        put("Mods", "Моды");
        put("Profiles", "Профили");
        put("Themes", "Темы");
        put("Preferences", "Настройки");
        put("Edit HUD", "Настроить HUD");
        put("Close", "Закрыть");
        put("MOD CONFIG", "МОДЫ И КОНФИГ");
        put("PERSONALIZATION", "ПЕРСОНАЛИЗАЦИЯ");
        put("Settings", "Параметры");
        put("Done", "Готово");
        put("Reset", "Сбросить");
        put("Show", "Показать");
        put("NONE", "НЕТ");
        put("Search...", "Поиск...");
        put("Recording... (ESC to clear)", "Нажмите клавишу... (ESC — сброс)");
        put("Looks like there is nothing here. Try another category?", "Здесь ничего не найдено. Попробуйте другую категорию.");

        // Mod Categories
        put("All", "Все");
        put("Combat", "Бой (PvP)");
        put("HUD", "Интерфейс");
        put("Utility & QoL", "Утилиты");
        put("3rd Party", "Сторонние");

        // Themes Page
        put("RTConfig UI Theme", "Тема интерфейса RTConfig");
        put("Color Presets", "Готовые палитры");
        put("Custom UI Palette", "Своя палитра интерфейса");
        put("Reset Red-Black", "Сброс (Red-Black)");
        put("ACTIVE", "АКТИВНА");
        put("Custom Palette", "Своя палитра");
        put("Red-Black", "Красно-чёрная");
        put("Default high-contrast crimson", "Контрастная багровая (по умолчанию)");
        put("Crimson Carbon", "Алый карбон");
        put("Deep obsidian & scarlet", "Глубокий обсидиан и алый акцент");
        put("Midnight Blue", "Полночный синий");
        put("Classic cool cobalt", "Классический холодный кобальт");
        put("Violet Neon", "Фиолетовый неон");
        put("Synth amethyst dark", "Тёмный неоновый аметист");
        put("Emerald Matrix", "Изумрудная матрица");
        put("Tactical dark jade", "Тактический тёмный нефрит");
        put("Light Crimson", "Светлая багровая");
        put("Clean daylight contrast", "Чистая дневная контрастная тема");
        put("Accent Color", "Акцентный цвет");
        put("Active buttons, toggles, sliders, and highlights", "Активные кнопки, переключатели, ползунки и подсветка");
        put("Window Background", "Фон окна");
        put("Main configuration panel background", "Основной фон панели настроек");
        put("Sidebar Background", "Фон боковой панели");
        put("Left navigation rail background (supports alpha)", "Левая панель навигации (поддерживает прозрачность)");
        put("Surface / Cards", "Карточки и блоки");
        put("Option containers, mod cards, and input fields", "Контейнеры настроек, карточки модов и поля ввода");
        put("Borders & Dividers", "Рамки и разделители");
        put("Panel hairlines, card dividers, and outlines", "Тонкие линии панелей, разделители и обводки");
        put("Primary Text", "Основной текст");
        put("Headings, option labels, and muted subtext", "Заголовки, названия опций и подписи");

        // Preferences
        put("GUI Settings", "Настройки GUI");
        put("Behavior", "Поведение");
        put("Search", "Поиск");
        put("Animations", "Анимации");
        put("Global", "Общие");
        put("Pages", "Страницы");
        put("Toggles", "Переключатели");
        put("Sliders", "Ползунки");
        put("General", "Основное");
        put("Language", "Язык интерфейса");
        put("Choose the interface language for RTConfig menus (English or Russian)", "Выберите язык интерфейса меню RTConfig (английский или русский)");
        put("English", "English");
        put("Русский", "Русский");
        put("RTConfig Keybind", "Клавиша меню RTConfig");
        put("Choose what key opens the RTConfig UI", "Выберите клавишу для открытия меню RTConfig");
        put("Enable Blur", "Размытие фона");
        put("Use custom GUI scale", "Свой масштаб GUI");
        put("Custom GUI scale", "Значение масштаба GUI");
        put("Opening Behavior", "Поведение при открытии");
        put("Choose which page will show when you open RTConfig", "Какая страница откроется при запуске меню RTConfig");
        put("Previous page", "Предыдущая страница");
        put("Smart reset", "Умный сброс");
        put("Show opening page animation", "Анимация первой страницы");
        put("Whether or not to show the page switch animation when opening RTConfig", "Проигрывать анимацию переключения страницы при открытии меню");
        put("Time before reset", "Время до сброса (сек)");
        put("How much time (in seconds) before opening back to the \"Mods\" page", "Через сколько секунд сбрасывать меню обратно на страницу модов");
        put("Search Distance", "Порог поиска (Левенштейн)");
        put("The maximum Levenshtein distance to search for similar config names", "Максимальное расстояние Левенштейна для нечёткого поиска");
        put("Opening Animation", "Анимация открытия");
        put("Plays an animation when opening the GUI", "Плавная анимация при открытии меню");
        put("Closing Animation", "Анимация закрытия");
        put("Plays an animation when closing the GUI", "Плавная анимация при закрытии меню");
        put("Opening Time", "Длительность анимации");
        put("The duration of the opening and closing animations, in seconds", "Длительность открытия и закрытия меню в секундах");
        put("Opening Type", "Тип анимации");
        put("The type of opening/closing animation to use", "Стиль анимации открытия/закрытия окна");
        put("Subtle", "Мягкая");
        put("Full", "Полная");
        put("Show Page Animations", "Анимация страниц");
        put("Enables or disables the page switch animation", "Включает или отключает анимацию смены страниц");
        put("Page Animation Duration", "Длительность смены страниц");
        put("The duration of the page switch animation, in seconds", "Время перехода между страницами в секундах");
        put("Toggle Switch Bounce", "Пружинящие переключатели");
        put("Enables or disables the bounce animation on toggle switches", "Плавный отскок на переключателях");
        put("Tracker Response Time", "Отклик ползунка (мс)");
        put("The time it takes for the slider tracker to move, in milliseconds", "Скорость движения индикатора ползунка в миллисекундах");
        put("Auto Update", "Автообновление");
        put("Automatically check for updates when the game starts", "Проверять обновления при запуске игры");
        put("Release Channel", "Канал обновлений");
        put("Releases", "Релизы");
        put("Pre-Releases", "Пре-релизы");
        put("Debug Mode", "Режим отладки");
        put("Show First Launch Message", "Показать приветствие");
        put("Shows the first launch message again", "Снова показать сообщение первого запуска");

        // Builtin HUDs
        put("RTConfig HUDs", "HUD элементы RTConfig");
        put("FPS Counter", "Счётчик FPS");
        put("CPS Counter", "Счётчик CPS");
        put("Ping Counter", "Счётчик пинга");
        put("Coordinates", "Координаты (XYZ)");
        put("Speed (b/s)", "Скорость (бл/с)");
        put("Session Timer", "Таймер сессии");
        put("Performance", "Производительность");
        put("World", "Мир");
        put("Movement", "Скорость");
        put("Session", "Сессия");
        put("Show Right Click (RMB)", "Показывать ПКМ (RMB)");
        put("Compact Format", "Компактный формат");
        put("Include Vertical (Y)", "Учитывать вертикаль (Y)");

        // RTConfig Tweaks
        put("RTConfig Tweaks", "Утилиты RTConfig");
        put("Auto-GG", "Авто-GG (по бинду)");
        put("Enable Keybind Auto-GG", "Включить Auto-GG по бинду");
        put("Send your configured GG message immediately when pressing the keybind.", "Отправляет сообщение GG в чат сразу при нажатии назначенной клавиши.");
        put("Auto-GG Keybind", "Бинд Auto-GG");
        put("Press this key in-game to send your GG message.", "Нажмите эту клавишу в игре для мгновенной отправки GG.");
        put("GG Message", "Текст сообщения GG");
        put("Message sent in chat when the Auto-GG keybind is pressed.", "Сообщение, отправляемое в чат по нажатию бинда.");
        put("Auto-GG Cooldown (ms)", "Задержка от спама (мс)");
        put("Minimum cooldown between Auto-GG sends to prevent accidental spam.", "Минимальная задержка между срабатываниями Auto-GG от спама.");
        put("Auto-GG Toast", "Уведомление Auto-GG");
        put("Show a subtle notification when GG is sent via keybind.", "Показывать уведомление при отправке GG по бинду.");

        put("Chat & Alerts", "Чат и уведомления");
        put("Chat Mention Alert", "Уведомление об упоминании");
        put("Show a toast notification when your IGN or custom keyword is mentioned in chat.", "Показывать уведомление, если в чате упомянули ваш ник или слово.");
        put("Custom Keyword", "Своё ключевое слово");
        put("Optional extra keyword to trigger a chat mention alert.", "Дополнительное слово для триггера уведомления в чате.");
        put("Highlight Mentions in Chat (10s)", "Подсветка слова/ника в чате (10с)");
        put("Highlight your IGN or keyword directly inside chat messages for 10 seconds, then smoothly fade out.", "Подсвечивает ваш ник или ключевое слово прямо в сообщении чата на 10 секунд, затем плавно затухает.");
        put("Mention Highlight Color", "Цвет подсветки в чате");
        put("Color used to highlight mentioned words and the message accent in chat.", "Цвет выделения упомянутого слова и акцента строки в чате.");
        put("Test Toast Notification", "Проверить уведомления");
        put("Send a test notification toast to verify on-screen alerts.", "Отправляет тестовое уведомление на экран для проверки работы.");
        put("Test Toast", "Тест");

        put("CPS Alert", "Оповещение о CPS");
        put("CPS Peak Toast", "Уведомление о пике CPS");
        put("Display a toast notification when your left-click CPS reaches the threshold.", "Показывать уведомление при достижении порога кликов в секунду.");
        put("CPS Peak Threshold", "Порог CPS");
        put("Minimum LMB CPS required to trigger a peak toast alert.", "Минимальный ЛКМ CPS для срабатывания оповещения.");

        // RTConfig Interface (Animated Chat, Animated Tab, Backgrounds, Copy, Font Fix, Numeric Ping, Layout)
        put("RTConfig Interface", "Интерфейс и Анимации");
        put("Quick Studios", "Быстрые редакторы");
        put("Move & Resize Chat / Tab (Edit HUD)", "Позиция и размер Чата / Tab (Edit HUD)");
        put("Open interactive Edit-HUD editor: LMB drag to move, mouse wheel to resize, RMB to reset.", "Интерактивный редактор: ЛКМ — двигать, колёсико мыши — масштаб, ПКМ — сброс.");
        put("Open Layout Editor", "Редактор HUD");
        put("Animation Speed & Curve Studio", "Студия анимаций (Полоса и Кривая)");
        put("Open visual bar & easing-curve editor for Chat and Tab animations with live preview.", "Наглядный редактор скорости, плавности на полоске и кривой с живым превью.");
        put("Open Studio", "Открыть студию");
        put("Animated Chat", "Анимированный чат");
        put("Enable Animated Chat", "Включить анимацию чата");
        put("Disabled by default. Enable to smoothly animate chat opening and incoming messages.", "Выключено по умолчанию. Включите для плавной анимации открытия чата и сообщений.");
        put("Chat Open Duration (ms)", "Скорость открытия чата (мс)");
        put("Duration of the chat open/close animation in milliseconds.", "Длительность анимации открытия и закрытия чата в миллисекундах.");
        put("Chat Easing", "Плавность чата (Easing)");
        put("Smoothness curve used for chat animation.", "Кривая плавности для анимации чата.");
        put("Chat Open Direction", "Направление анимации чата");
        put("Direction the chat glides from when opening.", "Откуда выезжает чат при открытии.");
        put("Chat Slide Distance (px)", "Дистанция сдвига чата (px)");
        put("Pixel offset applied during chat open animation.", "Смещение чата в пикселях во время анимации.");
        put("Fade Chat Alpha", "Плавная прозрачность чата");
        put("Smoothly fade chat opacity while opening.", "Плавное появление прозрачности чата.");
        put("Chat Scale Pop", "Зум-эффект чата (Scale Pop)");
        put("Add subtle zoom scale effect when opening chat.", "Добавляет лёгкое увеличение масштаба при открытии чата.");
        put("Incoming Message Slide (ms)", "Выезд новых сообщений (мс)");
        put("Duration in milliseconds for new chat messages sliding in (0 = off).", "Время плавного появления новых строк чата (0 = выкл).");

        put("Chat Style & Font", "Стиль чата и шрифт");
        put("Chat Background Style", "Фон чата (Стиль / Убрать фон)");
        put("Remove vanilla gray chat box or apply Liquid Glass, Frosted Glass, Dark, or Neon backdrop.", "Позволяет убрать серый ванильный фон или включить Жидкое стекло, Матовый, Тёмный или Неон.");
        put("Chat Background Opacity (%)", "Прозрачность фона чата (%)");
        put("Adjust backdrop intensity for custom Chat styles.", "Настраивает плотность фона для выбранного стиля чата.");
        put("Double-Click to Copy Message", "Копировать по двойному клику");
        put("Double-click any chat message to copy its clean text to clipboard.", "Двойной клик по любому сообщению в чате копирует его чистый текст в буфер обмена.");
        put("Readable Scaled Font (Chat & Tab)", "Чёткий шрифт при уменьшении (Chat & Tab)");
        put("Fixes broken/unreadable Cyrillic and Latin letters when scaling Chat or Tab below 1.0x.", "Фиксит баг битых/нечитаемых символов кириллицы и латиницы при уменьшении чата и Tab.");
        put("Auto Smooth Fix (Recommended)", "Авто-сглаживание (Рекомендуется)");
        put("Crisp Unicode Font + Smooth GL", "Чёткий Unicode-шрифт + сглаживание");
        put("Vanilla (Unfiltered)", "Ванильный (Без фикса)");

        put("Chat QoL (BedWars)", "Улучшения чата (BedWars)");
        put("Compact Duplicate Chat [xN]", "Склеивать повторы чата [xN]");
        put("Collapse repeated consecutive messages (spam/server notices) into a single line with [xN].", "Объединяет повторяющиеся подряд сообщения в одну строку со счётчиком [xN].");
        put("Extended Chat History (1000 Lines)", "История чата (1000 строк)");
        put("Increase chat scrollback history from 100 to 1000 lines like modern 1.21 chat mods.", "Увеличивает историю чата со 100 до 1000 строк (как в новых модах 1.21).");
        put("Chat Timestamps [HH:mm]", "Время в чате [ЧЧ:мм]");
        put("Prefix incoming chat messages with subtle gray [HH:mm] timestamps.", "Добавляет аккуратную серую отметку времени [ЧЧ:мм] к сообщениям.");

        put("Tab Style", "Стиль фона Tab");
        put("Tab Background Style", "Фон Tab (Стиль / Убрать фон)");
        put("Remove vanilla gray Tab box or apply Liquid Glass, Frosted Glass, Dark, or Neon backdrop.", "Позволяет убрать серый фон Tab или включить Жидкое стекло, Матовый, Тёмный или Неон.");
        put("Tab Background Opacity (%)", "Прозрачность фона Tab (%)");
        put("Adjust backdrop intensity for custom Tab styles.", "Настраивает плотность фона для выбранного стиля Tab.");
        put("Vanilla", "Ванильный (Стандарт)");
        put("None (Clear)", "Убрать фон (Прозрачный)");
        put("Liquid Glass", "Жидкое стекло (Liquid Glass)");
        put("Frosted Glass", "Матовое стекло (Frosted)");
        put("RTConfig Dark", "Тёмный RTConfig");
        put("Neon Accent", "Неоновый акцент");

        put("Animated Tab", "Анимированный Tab");
        put("Tab Animation Studio (Bar & Curve)", "Студия анимации Tab (Полоса и Кривая)");
        put("Tune Tab animation speed and smoothness on an interactive bar with live preview.", "Настройка скорости и плавности Tab на полоске с графиком и живым превью.");
        put("Enable Animated Tab", "Включить анимацию Tab");
        put("Disabled by default. Enable to smoothly animate opening and closing the player list (Tab).", "Выключено по умолчанию. Включите для плавной анимации списка игроков (Tab).");
        put("Tab Open Duration (ms)", "Скорость анимации Tab (мс)");
        put("Duration of Tab open and close animations in milliseconds.", "Длительность открытия и закрытия Tab в миллисекундах.");
        put("Tab Easing", "Плавность Tab (Easing)");
        put("Smoothness curve used for Tab list animation.", "Кривая плавности для анимации списка Tab.");
        put("Tab Open Direction", "Направление анимации Tab");
        put("Direction the player list slides from when opening.", "Откуда появляется список игроков Tab.");
        put("Tab Slide Distance (px)", "Дистанция сдвига Tab (px)");
        put("Pixel offset applied when animating the Tab list.", "Смещение списка Tab в пикселях во время анимации.");
        put("Fade Tab Alpha", "Плавная прозрачность Tab");
        put("Smoothly fade Tab list opacity during open/close animations.", "Плавное изменение прозрачности при открытии и закрытии Tab.");
        put("Tab Scale Pop", "Зум-эффект Tab (Scale Pop)");
        put("Add subtle scale zoom when opening and closing Tab.", "Лёгкое масштабирование при открытии и закрытии Tab.");

        put("Ease Out Expo", "Ease Out Expo (Быстрая 1.21)");
        put("Ease Out Quad", "Ease Out Quad (Мягкая)");
        put("Ease Out Cubic", "Ease Out Cubic (Плавная)");
        put("Ease Out Back", "Ease Out Back (Пружина)");
        put("Linear", "Линейная");
        put("Bottom -> Up", "Снизу -> Вверх");
        put("Left -> Right", "Слева -> Направо");
        put("Top -> Down", "Сверху -> Вниз");
        put("Center Pop", "Из центра (Pop)");
        put("Center Scale", "Из центра (Масштаб)");

        put("Tab Ping", "Пинг в Tab");
        put("Numeric Ping in Tab", "Пинг игроков в цифрах");
        put("Display exact ping in ms next to players instead of signal bars.", "Отображает точный пинг в мс рядом с игроками вместо полосок.");
        put("Color-Code Ping", "Цветная подсветка пинга");
        put("Color player ping text by latency (green/yellow/orange/red).", "Окрашивает пинг по задержке (зелёный/жёлтый/оранжевый/красный).");
        put("Ping Text Shadow", "Тень текста пинга");
        put("Render drop shadow on numeric Tab ping values.", "Рисует тень у цифр пинга в Tab.");
        put("Show Your Own Ping Header", "Показывать ваш пинг сверху");
        put("Draw a compact latency badge with your own ping above the Tab list.", "Показывает плашку с вашим пингом над списком Tab.");

        put("HUD Layout", "Расположение HUD");
        put("Layout Editor", "Редактор элементов");
        put("Open Vanilla Layout Editor", "Редактор элементов игры");
        put("Open interactive Edit-HUD editor to drag (LMB) and resize (Mouse Wheel) Chat, Tab, F3, Scoreboard, BossBar, and Hotbar.", "Открывает редактор как Edit HUD: ЛКМ — двигать, колёсико — размер (Чат, Tab, F3, Скорборд, Боссбар, Хотбар).");
        put("Open Editor", "Открыть редактор");
        put("Reset All Vanilla Positions", "Сбросить все позиции");
        put("Restore default vanilla positions and 1.0x scales for all vanilla elements.", "Восстанавливает стандартное ванильное положение и масштаб 1.0x для всех элементов.");
        put("Reset All", "Сбросить всё");

        put("Chat Layout", "Позиция чата");
        put("Tab Layout", "Позиция Tab");
        put("F3 Debug Layout", "Позиция F3");
        put("Scoreboard Layout", "Позиция скорборда");
        put("BossBar Layout", "Позиция боссбара");
        put("Hotbar Layout", "Позиция хотбара");
        put("Chat Offset X", "Чат смещение X");
        put("Chat Offset Y", "Чат смещение Y");
        put("Chat Scale", "Масштаб чата");
        put("Tab Offset X", "Tab смещение X");
        put("Tab Offset Y", "Tab смещение Y");
        put("Tab Scale", "Масштаб Tab");
        put("F3 Offset X", "F3 смещение X");
        put("F3 Offset Y", "F3 смещение Y");
        put("F3 Scale", "Масштаб F3");
        put("Scoreboard Offset X", "Скорборд смещение X");
        put("Scoreboard Offset Y", "Скорборд смещение Y");
        put("Scoreboard Scale", "Масштаб скорборда");
        put("BossBar Offset X", "БоссБар смещение X");
        put("BossBar Offset Y", "БоссБар смещение Y");
        put("BossBar Scale", "Масштаб БоссБара");
        put("Hotbar Offset X", "Хотбар смещение X");
        put("Hotbar Offset Y", "Хотбар смещение Y");
        put("Hotbar Scale", "Масштаб хотбара");

        // 3+ Visual Features (RTConfig Visuals)
        put("RTConfig Visuals", "Визуальные эффекты");
        put("Crosshair", "Прицел");
        put("Custom Crosshair", "Кастомный прицел");
        put("Replace the vanilla crosshair with your own custom pixel-art crosshair in vanilla size & style.", "Заменяет стандартный прицел на ваш пиксельный прицел в размере и стиле ванили.");
        put("Draw Custom Crosshair", "Нарисовать прицел");
        put("Open the 15x15 pixel painter to draw your crosshair with vanilla Minecraft sizing.", "Открывает редактор 15x15 пикселей, чтобы нарисовать свой прицел в ванильном размере.");
        put("Open Painter", "Рисовать");
        put("Vanilla Color Inversion", "Инверсия цвета (как в ваниле)");
        put("Blend crosshair using Minecraft's classic inverted color shader so it stays visible on any block.", "Классическая инверсия цвета Minecraft, чтобы прицел был виден на любом фоне.");
        put("Crosshair Color", "Цвет прицела");
        put("Custom color used when Vanilla Color Inversion is turned off.", "Свой цвет прицела (работает при выключенной ванильной инверсии).");
        put("Outline", "Обводка прицела");
        put("Draw a crisp 1px dark outline around colored crosshair pixels.", "Тёмная обводка толщиной 1px вокруг цветного прицела.");
        put("Crosshair Pixel Scale", "Масштаб пикселей прицела");
        put("1.0x matches the exact default Minecraft crosshair size (1:1 GUI pixels).", "1.0x в точности соответствует размеру обычного прицела Minecraft (1:1 пиксели).");
        put("Dynamic Spread", "Динамический разброс");
        put("Expand outer crosshair pixels slightly while sprinting or airborne.", "Слегка раздвигает внешние пиксели прицела при беге и в прыжке.");

        put("Hit Color", "Цвет удара (Hit Color)");
        put("Custom Hit Color", "Свой цвет удара");
        put("Replace the red damage flash on entities with a custom color & alpha.", "Меняет стандартную красную вспышку при ударе на ваш цвет и прозрачность.");
        put("Hit Tint Color", "Цвет подсветки урона");
        put("Color and opacity applied to entities taking damage.", "Цвет и альфа-канал, применяемые к мобам и игрокам при уроне.");
        put("Apply to Self", "Применять к себе");
        put("Also tint your own player model with the custom hit color.", "Окрашивать и вашу собственную модель игрока при получении урона.");

        put("Time & Weather", "Время и погода");
        put("Enable Time Changer", "Своё время суток");
        put("Override the client-side sky and world time without affecting the server.", "Меняет время суток и небо только у вас на клиенте.");
        put("Time Preset", "Пресет времени");
        put("Quick preset or use custom slider time below.", "Быстрый пресет или точный ползунок тиков ниже.");
        put("Custom Slider", "Свой ползунок");
        put("Sunrise (0)", "Рассвет (0)");
        put("Noon (6000)", "Полдень (6000)");
        put("Sunset (12500)", "Закат (12500)");
        put("Midnight (18000)", "Полночь (18000)");
        put("Custom World Time", "Время мира (тики)");
        put("Exact world time in ticks (0 = dawn, 6000 = noon, 18000 = midnight).", "Точное время суток в тиках (0 = рассвет, 6000 = день, 18000 = ночь).");
        put("Enable Weather Changer", "Своя погода");
        put("Override client-side weather appearance.", "Визуальная смена погоды только на клиенте.");
        put("Weather Type", "Тип погоды");
        put("Forced client weather mode.", "Принудительный режим погоды.");
        put("Clear", "Ясно");
        put("Rain", "Дождь");
        put("Thunder", "Гроза");

        put("PvP View & Smooth Zoom", "PvP обзор и Зум");
        put("Zoom & Camera", "Зум и FOV");
        put("Visibility", "Видимость");
        put("Enable Smooth Zoom", "Плавный Зум (Zoom)");
        put("Smoothly zooms FOV while holding the keybind without altering your mouse camera mode.", "Плавно приближает только FOV при удержании клавиши, не делая саму камеру кинематографичной.");
        put("Zoom Keybind", "Бинд Зума");
        put("Hold this key in-game to smoothly zoom FOV.", "Удерживайте эту клавишу в игре для плавного приближения FOV.");
        put("Zoom Target FOV", "FOV при приближении");
        put("Target camera FOV while holding the zoom key.", "Целевой FOV камеры во время удержания клавиши зума.");
        put("Zoom Smoothness", "Плавность Зума");
        put("Controls how smoothly and quickly FOV zooms in and out.", "Регулирует скорость и плавность приближения и отдаления FOV.");
        put("Zoom Animation Curve", "Кривая плавности Зума");
        put("Easing curve used when zooming FOV in and out.", "Кривая сглаживания при приближении и возврате FOV.");
        put("Smooth Expo", "Smooth Expo (Мягкая)");
        put("Cubic Ease", "Cubic Ease (Кубическая)");
        put("Fullbright (Night Gamma)", "Fullbright (Яркость 100%)");
        put("Boosts client gamma so caves and shadows stay clearly visible.", "Максимальная яркость в темноте и пещерах.");
        put("Disable Hurt Camera Shake", "Без тряски экрана (NoHurtCam)");
        put("Removes disorienting camera tilt when taking damage.", "Отключает тряску камеры при получении урона.");

        put("FreeLook (360°)", "FreeLook (Обзор 360°)");
        put("Enable FreeLook", "Включить FreeLook (360°)");
        put("Orbit the camera 360 degrees around your player while keeping movement/aim locked.", "Свободный обзор камерой на 360° вокруг персонажа без поворота тела и сбивания моста.");
        put("FreeLook Keybind", "Бинд FreeLook");
        put("Keybind to activate 360-degree FreeLook camera (default F7).", "Клавиша активации свободного обзора (по умолчанию F7).");
        put("FreeLook Mode", "Режим FreeLook");
        put("Choose between Hold-to-orbit or Toggle press.", "Удержание клавиши или переключение одним нажатием.");
        put("Hold", "Удержание (Hold)");
        put("Toggle", "Переключение (Toggle)");
        put("Invert Vertical Pitch", "Инвертировать вертикаль");
        put("Invert vertical mouse movement inside FreeLook.", "Инвертирует движение мыши вверх/вниз в режиме FreeLook.");

        put("Block Overlay", "Подсветка блока (Overlay)");
        put("Custom Block Highlight", "Своя подсветка блока");
        put("Highlight the block you are aiming at with a custom outline and optional fill.", "Заменяет чёрную рамку наведения на цветную обводку и заливку блока.");
        put("Outline Color", "Цвет обводки блока");
        put("Color of the targeted block wireframe.", "Цвет линий обводки выбранного блока.");
        put("Outline Width", "Толщина обводки");
        put("Line thickness of the block selection box.", "Толщина линий рамки выделения блока.");
        put("Fill Selected Block", "Заливка выбранного блока");
        put("Render a translucent colored fill on the targeted block faces.", "Полупрозрачная заливка граней блока при наведении.");
        put("Fill Color", "Цвет заливки");
        put("Translucent face fill color for targeted blocks.", "Цвет полупрозрачной заливки блока.");

        // RTConfig Optimizer (Badlion-style FPS Optimization)
        put("RTConfig Optimizer", "Оптимизация (Badlion FPS)");
        put("FPS & Entities", "FPS и сущности");
        put("Particles & Render", "Частицы и рендер");
        put("World & Overlays", "Мир и эффекты");
        put("Enable Optimization Suite", "Включить систему оптимизации");
        put("Master switch for all Badlion-style FPS optimizations.", "Общий тумблер для всей системы оптимизации FPS (в стиле Badlion).");
        put("Unfocused FPS Limiter", "Ограничить FPS в фоне");
        put("Reduce framerate when Minecraft window is minimized or unfocused.", "Снижает FPS, когда окно Minecraft свёрнуто или неактивно.");
        put("Unfocused Max FPS", "Макс. FPS в фоне");
        put("Maximum FPS allowed while Minecraft is unfocused.", "Максимальный лимит FPS в свёрнутом окне.");
        put("Entity Render Distance Culling", "Дальность рендера сущностей");
        put("Skip rendering entities beyond a chosen block distance.", "Не рендерит сущности дальше заданного расстояния в блоках.");
        put("Max Entity Distance", "Макс. дистанция сущностей");
        put("Maximum distance in blocks to render entities.", "Максимальная дальность отрисовки сущностей в блоках.");
        put("Also Cull Distant Players", "Отсекать дальних игроков");
        put("Apply entity distance culling to remote players as well.", "Применять отсечение по дальности также к другим игрокам.");
        put("Hide XP Orbs", "Скрыть сферы опыта (XP)");
        put("Skip rendering experience orbs on the ground.", "Отключает отрисовку сфер опыта на земле.");
        put("Hide Armor Stands", "Скрыть стойки для брони");
        put("Skip rendering decorative armor stands in hubs and lobbies.", "Не рендерит декоративные стойки для брони в лобби.");
        put("Limit Active Particles", "Лимит активных частиц");
        put("Cap the total number of concurrent particles in the world.", "Ограничивает количество одновременных частиц в мире.");
        put("Max Particles", "Макс. частиц");
        put("Maximum particle count allowed before older particles are dropped.", "Максимальный порог активных частиц.");
        put("Disable Block Break Particles", "Убрать частицы ломания блоков");
        put("Hide block digging and break particles for higher FPS in BedWars.", "Скрывает частицы разрушения блоков для стабильного FPS в BedWars.");
        put("Disable Enchantment Glint", "Отключить блеск зачарований");
        put("Disable animated glint shimmer on enchanted armor and weapons.", "Отключает переливание зачарований на броне и оружии.");
        put("Disable Vignette", "Отключить виньетку (Vignette)");
        put("Remove the dark screen-edge vignette overlay.", "Убирает затемнение по краям экрана.");
        put("Disable Portal Overlay", "Убрать эффект портала");
        put("Hide the swirling Nether portal screen distortion overlay.", "Скрывает искажение экрана внутри портала в Нижний мир.");
        put("Low Fire Overlay", "Низкий огонь (Low Fire)");
        put("Lower the first-person fire overlay height when burning.", "Опускает пламя огня от первого лица, освобождая обзор.");
        put("Fire Vertical Offset", "Смещение огня по высоте");
        put("Vertical shift of first-person fire (negative lowers the flame).", "Сдвиг огня по вертикали (отрицательное значение опускает огонь).");
        put("Hide Rain & Snow", "Отключить дождь и снег");
        put("Disable weather particle sheets in the world for cleaner visibility & FPS.", "Скрывает осадки в мире для чистого обзора и прироста FPS.");

        put("Memory", "Память (RAM)");
        put("Auto Memory Trim", "Авто-очистка памяти");
        put("Automatically trim unused JVM memory when heap usage exceeds 80%.", "Автоматически очищает память JVM при загрузке кучи выше 80%.");
        put("Clear RAM & Run GC", "Очистить RAM (GC)");
        put("Trigger JVM garbage collection and clear temporary UI caches.", "Запускает сборку мусора JVM и сбрасывает временные кэши интерфейса.");
        put("Clean Now", "Очистить");

        // Preferences Custom Background
        put("Custom Background", "Свой фон меню");
        put("Custom Config Background", "Своё изображение / GIF на фоне");
        put("Render a custom static image or animated GIF as the RTConfig menu background", "Отображает выбранную картинку или анимированный GIF на фоне окна RTConfig.");
        put("Background Image Opacity", "Непрозрачность фона");
        put("Visibility of the custom image or animated GIF inside the config window", "Прозрачность пользовательской картинки или GIF-анимации в окне конфига.");
        put("Select Background (PNG / JPG / GIF)", "Выбрать фон (PNG / JPG / GIF)");
        put("Choose an image or animated GIF file for your RTConfig background", "Выберите файл изображения или анимированный GIF для фона RTConfig.");
        put("Browse...", "Обзор...");
        put("Select RTConfig Background (PNG, JPG, GIF)", "Выберите фон RTConfig (PNG, JPG, GIF)");
        put("RTConfig Background", "Фон RTConfig");
        put("Clear Custom Background", "Сбросить свой фон");
        put("Reset RTConfig background back to the solid theme color", "Возвращает стандартный однотонный цвет фона темы.");

        // Shaders & Resource Packs + Downloader
        put("Shaders", "Шейдеры");
        put("Resource Packs", "Ресурспаки");
        put("Installed", "Установленные");
        put("Downloader", "Загрузчик");
        put("Refresh", "Обновить");
        put("Open Folder", "Открыть папку");
        put("Disable Shaders", "Откл. шейдеры");
        put("Apply Packs", "Применить паки");
        put("Modrinth", "Modrinth");
        put("Minecraft-Inside", "Minecraft-Inside");
        put("Favorite Shaders", "Избранные шейдеры");
        put("All Shader Packs", "Все шейдеры");
        put("Favorite Resource Packs", "Избранные ресурспаки");
        put("All Resource Packs", "Все ресурспаки");
        put("Active", "Активен");
        put("Enable", "Включить");
        put("Disable", "Отключить");
        put("Selected (click Apply Packs)", "Выбран (нажмите Применить паки)");
        put("Available", "Доступен");
        put("Folder", "Папка");
        put("ZIP", "ZIP");
        put("Download", "Скачать");
        put("Downloading...", "Скачивание...");
        put("Searching...", "Поиск...");
        put("No results found. Try another keyword or direct URL.", "Ничего не найдено. Попробуйте другой запрос или прямую ссылку.");
        put("OptiFine Shaders not detected", "Шейдеры OptiFine не обнаружены");
        put("Downloading from direct URL...", "Скачивание по прямой ссылке...");

        // Interface: Chat Peek + Custom Tab BG & Font Outline
        put("View-Only Chat Peek", "Просмотр чата без ввода (Chat Peek)");
        put("Hold a keybind to peek at full chat history without opening the text input bar.", "Показывает историю чата при удержании клавиши, не блокируя управление и без строки ввода.");
        put("Chat Peek Keybind", "Клавиша просмотра чата");
        put("Hold this key in-game to read chat history without locking movement or opening chat input.", "Удерживайте эту клавишу в игре для чтения чата на ходу.");
        put("Chat Peek Lines", "Строк при просмотре");
        put("Number of chat lines displayed while holding the Chat Peek key.", "Сколько строк истории показывать при удержании клавиши.");
        put("Custom Tab Background Color", "Свой цвет фона Tab");
        put("Add or tint the Tab list backdrop with any custom RGBA color.", "Добавляет или перекрашивает фон списка игроков в Tab любым цветом RGBA.");
        put("Tab Background Color", "Цвет фона Tab");
        put("Custom RGBA background color applied to the Tab player list.", "Пользовательский цвет фона для списка игроков в Tab.");
        put("Custom Tab Font Color", "Свой цвет шрифта в Tab");
        put("Override default Tab player name & header text color.", "Заменяет стандартный цвет текста имён и заголовков в Tab.");
        put("Tab Font Color", "Цвет шрифта Tab");
        put("Text color applied to Tab player names when Custom Tab Font Color is enabled.", "Цвет текста в Tab при включённой замене цвета шрифта.");
        put("Tab Font Outline", "Обводка шрифта в Tab");
        put("Choose text edge style for Tab names: None, Shadow, 4-Way Crisp Outline, or Neon Glow.", "Стиль контура текста в Tab: Без тени, Ванильная тень, Чёткая обводка (4 стороны) или Неон.");
        put("Vanilla Shadow", "Ванильная тень");
        put("No Shadow", "Без тени");
        put("4-Way Crisp Outline", "Чёткая обводка (4 стороны)");
        put("Neon Glow", "Неоновое свечение");
        put("Tab Font Outline Color", "Цвет обводки шрифта Tab");
        put("Color of the 4-way outline or glow around Tab text.", "Цвет контурной обводки или свечения текста в Tab.");

        // Visuals: Crosshair Grid/Frames + Block Overlay Styles/Pattern + Entity Overlay + Kill Effects
        put("Open the pixel & frame-animation studio (15x15, 24x24, 32x32 and up to 16 frames).", "Открыть студию рисования и покадровой анимации прицела (15x15, 24x24, 32x32, до 16 кадров).");
        put("Crosshair Grid Size", "Размер сетки прицела");
        put("Choose canvas resolution for drawing your crosshair (15x15, 24x24, or 32x32).", "Разрешение холста для рисования прицела (15x15, 24x24 или 32x32).");
        put("15x15 (Vanilla)", "15x15 (Ваниль)");
        put("24x24 (HD)", "24x24 (HD)");
        put("32x32 (Ultra)", "32x32 (Ультра)");
        put("Animation Frames", "Кадры анимации");
        put("Use a single static crosshair or cycle through 8 or 16 drawn frames.", "Один статичный кадр или покадровая анимация (8 либо 16 кадров).");
        put("Static (1 Frame)", "Статичный (1 кадр)");
        put("8 Frames", "8 кадров");
        put("16 Frames", "16 кадров");
        put("Animation FPS", "Скорость анимации (FPS)");
        put("Playback speed in frames per second for 8-frame or 16-frame crosshairs.", "Частота смены кадров в секунду для анимированного прицела.");
        put("Block Overlay Style", "Стиль обводки блока");
        put("Visual effect for block selection outline & fill (works with OptiFine Shaders).", "Визуальный стиль рамки и заливки блока (совместимо с шейдерами OptiFine).");
        put("Solid", "Сплошной цвет");
        put("2-Color Gradient", "Двухцветный градиент");
        put("Animated Rainbow", "Анимированная радуга");
        put("Inverted Contrast", "Инвертированная обводка");
        put("Pulsing Glow", "Пульсирующее свечение");
        put("Corner Brackets", "Уголки (Brackets)");
        put("Secondary Gradient Color", "Второй цвет градиента");
        put("Second palette color used for 2-Color Gradient & Pulsing styles.", "Второй цвет палитры для градиента и пульсирующей обводки.");
        put("Animation Speed", "Скорость анимации");
        put("Speed multiplier for animated Rainbow, Gradient, and Pulsing styles.", "Скорость перелива радуги, градиента и пульсации обводки.");
        put("Surface Pattern", "Рисунок на грани");
        put("Blinking Surface Drawing", "Еле видимый моргающий рисунок");
        put("Project a faint, gently blinking custom pixel pattern onto the aimed block face.", "Проецирует полупрозрачный моргающий рисунок на грань блока, на который вы смотрите.");
        put("Draw Block Surface Pattern", "Нарисовать рисунок на блоке");
        put("Open the 16x16 painter to draw your custom faint blinking block emblem.", "Открыть редактор 16x16 для рисования моргающего узора на блоке.");
        put("Draw Pattern", "Рисовать узор");
        put("Pattern Color", "Цвет рисунка");
        put("Base color of the drawn pattern projected on the block face.", "Основной цвет рисунка на грани блока.");
        put("Pattern Max Opacity", "Макс. яркость рисунка");
        put("Keeps the pattern subtle and barely visible (default 15%).", "Сохраняет рисунок еле видимым на блоке (по умолчанию 15%).");
        put("Pattern Blink Speed", "Скорость моргания рисунка");
        put("Entity Overlay", "Подсветка сущностей");
        put("Enable Entity Overlay", "Включить подсветку сущностей");
        put("Highlight players and mobs inside your attack reach with animated styles.", "Подсвечивает игроков и мобов на дистанции удара анимированной обводкой.");
        put("Trigger Distance (Blocks)", "Дистанция срабатывания (блоки)");
        put("Maximum reach distance to entity hitbox for highlighting (3.0 = melee reach).", "Максимальное расстояние до хитбокса для подсветки (3.0 = дистанция удара).");
        put("Target Filter", "Фильтр целей");
        put("Choose which entities receive the reach highlight overlay.", "Кого подсвечивать при приближении на дистанцию удара.");
        put("Players & Mobs", "Игроки и мобы");
        put("Players Only", "Только игроки");
        put("Mobs Only", "Только мобы");
        put("Entity Overlay Style", "Стиль подсветки сущностей");
        put("Visual style for entity hitboxes in range.", "Визуальный стиль рамки хитбокса сущностей.");
        put("Entity Outline Color", "Основной цвет обводки сущности");
        put("Primary color of entity hitbox highlight.", "Главный цвет обводки сущностей в радиусе.");
        put("Entity Secondary Color", "Второй цвет обводки сущности");
        put("Secondary color for gradient & animated entity highlight modes.", "Второй цвет для градиентных и анимированных режимов подсветки.");
        put("Entity Outline Width", "Толщина обводки сущности");
        put("Line thickness around entities within reach.", "Толщина линий рамки вокруг игрока/моба.");
        put("Entity Translucent Fill", "Полупрозрачная заливка сущности");
        put("Also render a soft translucent box fill over entities within reach.", "Добавляет мягкую полупрозрачную заливку поверх хитбокса цели.");
        put("Entity Fill Color", "Цвет заливки сущности");
        put("Fill tint color for entities inside reach.", "Цвет полупрозрачной заливки хитбокса.");
        put("Kill Effects", "Эффекты убийства (Kill Effects)");
        put("Enable Kill Effects", "Включить эффекты убийства");
        put("Kill Effect Style", "Стиль эффекта убийства");
        put("Choose between Cube Shatter, Lightning & Shockwave, or Soul Vortex.", "Выбор анимации: Разлёт кубиков, Молния и волна, или Вихрь душ.");
        put("Cube Shatter", "Разлёт кубиков");
        put("Lightning & Shockwave", "Молния и ударная волна");
        put("Soul Vortex", "Вихрь душ");
        put("Kill Effect Color", "Цвет эффекта убийства");
        put("Primary accent color of the kill animation.", "Основной цвет анимации при убийстве.");
        put("Effect Duration (s)", "Длительность эффекта (сек)");
        put("Duration of the kill effect animation in seconds.", "Продолжительность анимации эффекта убийства в секундах.");

        // Tweaks: ChatMacros
        put("Macro", "Макросы");
        put("ChatMacros", "ChatMacros");
        put("Open ChatMacros", "Открыть ChatMacros");
        put("Bind chat messages or commands with keybinds, cooldowns, and stock GL / GG macros.", "Бинды сообщений и команд с задержкой, включая стоковые GL и GG.");
        put("Custom Macros", "Свои макросы (+)");
        put("Custom Macros (+)", "Свои макросы (+)");
        put("Open Macros (+)", "Открыть макросы (+)");
        put("Quick Auto-GG", "Быстрый Auto-GG");

        // Built-in HUDs: Copy FPS Style + Theme Presets + Radio + Pixel Pet
        put("HUD Style & Copy", "Стиль HUD и копирование");
        put("Quick Copy", "Быстрое копирование");
        put("Copy FPS Style to Other HUDs", "Скопировать стиль FPS на остальные HUD");
        put("Clone FPS HUD colors, border, corner radius, scale & brackets to CPS, Ping, XYZ, Speed, Session & Radio.", "Копирует цвета, обводку, скругление, масштаб и скобки из FPS HUD в CPS, Ping, XYZ, Скорость, Сессию и Радио.");
        put("Copy FPS Style", "Копировать стиль FPS");
        put("Theme Presets", "Готовые темы HUD");
        put("HUD Theme Preset", "Пресет стиля HUD");
        put("Choose a preset style to apply across all built-in HUD counters at once.", "Выберите пресет оформления, чтобы сразу применить его ко всем счётчикам HUD.");
        put("RTConfig Crimson", "RTConfig Багровый");
        put("Frosted Minimal", "Матовый минимализм");
        put("Neon Accent", "Неоновый акцент");
        put("Clean No-Box", "Чистый текст (без фона)");
        put("Apply Theme to All HUDs", "Применить тему ко всем HUD");
        put("Apply the selected theme preset across FPS, CPS, Ping, XYZ, Speed, Session & Radio.", "Применяет выбранный пресет оформления ко всем встроенным HUD.");
        put("Apply Theme", "Применить тему");
        put("Media & Pet", "Музыка и Питомец");
        put("Radio Player HUD", "HUD Радио и музыки");
        put("Open Music Studio", "Открыть студию музыки");
        put("Open Radio", "Открыть Радио");
        put("Pixel Pet HUD", "HUD Пиксельный питомец");
        put("Customize Pixel Pet", "Настроить пиксельного питомца");
        put("Pet Studio", "Студия питомца");

        // Radio Module
        put("RTConfig Radio", "RTConfig Радио и музыка");
        put("Radio", "Радио");
        put("Music Volume (%)", "Громкость музыки (%)");
        put("Real-time gain control for played radio tracks.", "Регулировка громкости воспроизведения треков в реальном времени.");
        put("Playback Order", "Порядок воспроизведения");
        put("Choose sequential play, repeat single track, or shuffle.", "По очереди, повтор одного трека или случайный порядок.");
        put("Sequential", "По очереди");
        put("Repeat One", "Повтор трека");
        put("Shuffle", "Случайно (Shuffle)");
        put("Loop Playlist", "Зациклить плейлист");
        put("Automatically restart from track #1 when the end of playlist is reached.", "Автоматически запускать первый трек после окончания списка.");
        put("Hotkeys", "Горячие клавиши");
        put("Play / Pause Keybind", "Пауза / Воспроизведение");
        put("Toggle playback in-game without opening menus.", "Переключает воспроизведение музыки прямо в игре.");
        put("Next Track Keybind", "Следующий трек");
        put("Skip to the next song in your playlist.", "Переключает на следующий трек в плейлисте.");
        put("Previous Track Keybind", "Предыдущий трек");
        put("Go back to the previous song in your playlist.", "Возвращает предыдущий трек в плейлисте.");

        // Custom Main Menu
        put("RTConfig Main Menu", "Главное меню RTConfig");
        put("Main Menu", "Главное меню");
        put("Enable Custom Main Menu", "Включить своё Главное меню");
        put("Replace Minecraft's stock main menu with a customizable RTConfig menu & draggable buttons.", "Заменяет стандартное меню Minecraft на кастомное меню RTConfig с перетаскиванием кнопок.");
        put("Edit Main Menu Layout", "Редактор кнопок Главного меню");
        put("Open interactive studio to move, resize, or toggle Singleplayer, Multiplayer, Mods, Options, Quit & RTConfig buttons.", "Открывает студию для перемещения, изменения размера и скрытия кнопок меню.");
        put("Open Layout Studio", "Студия Главного меню");
        put("Background", "Фон");
        put("Choose Background Image / GIF", "Выбрать картинку / GIF фона");
        put("Choose Media", "Выбрать файл");
        put("Main menu background updated!", "Фон главного меню обновлён!");
        put("Clear Background", "Сбросить фон меню");
        put("Reset main menu wallpaper back to the sleek RTConfig dark gradient.", "Возвращает стандартный тёмный градиент RTConfig для главного меню.");
        put("Background Darkening (%)", "Затемнение фона (%)");
        put("Overlay scrim opacity above your main menu background wallpaper.", "Плотность тёмного наложения поверх картинки или GIF в главном меню.");

        // 7-Point Polish: Vector HUD Font, Enchant Glint Gradient, 3D Model Outline, Pack Browser Details
        put("Config Vector Font", "Векторный шрифт как в конфиге");
        put("Enchant Glint Gradient", "Градиент (как на зачаровании)");
        put("Entity Overlay Mode", "Режим обводки сущности");
        put("Choose between outlining the 3D articulated entity model silhouette or hitbox box.", "Выбор между обводкой по 3D-модельке сущности или по хитбоксу.");
        put("3D Model Outline", "По 3D-модельке сущности");
        put("Hitbox Box", "По коробке хитбокса");
        put("Visual style for entities in range.", "Визуальный стиль подсветки сущностей в радиусе.");
        put("Click for details & preview", "Нажмите для описания и скриншотов");
        put("Back", "Назад");
        put("Open Site", "Открыть сайт");
        put("Loading preview image...", "Загрузка превью...");
        put("Loading description...", "Загрузка описания...");
        put("Description", "Описание");
        put("No description available.", "Описание отсутствует.");

        // Custom Cursor & Studio
        put("Custom Cursor", "Кастомный курсор");
        put("Enable Custom Cursor", "Включить кастомный курсор");
        put("Replace the system mouse cursor inside Minecraft menus with a crisp custom or drawn cursor.", "Заменяет системный курсор мыши в меню Minecraft на чёткий кастомный или нарисованный курсор.");
        put("Open Cursor Studio", "Студия курсора");
        put("Draw your own 16x16 RGBA pixel cursor, set its click hotspot, pick a preset, or upload a PNG.", "Нарисуйте свой пиксельный курсор 16x16 RGBA, укажите точку клика, выберите пресет или загрузите PNG.");
        put("Cursor Studio", "Студия курсора");
        put("Cursor Style", "Стиль курсора");
        put("Choose a crisp built-in vector cursor, your 16x16 drawn cursor, or an uploaded PNG.", "Выберите встроенный векторный курсор, свой нарисованный 16x16 или загруженный PNG.");
        put("Vector Arrow", "Векторная стрелка");
        put("Classic Pixel", "Классический пиксель");
        put("Minimal Ring", "Минимальное кольцо");
        put("Precision Cross", "Точный крестик");
        put("Neon Blade", "Неоновый клинок");
        put("Custom Drawn (16x16)", "Свой рисунок (16x16)");
        put("Custom PNG", "Свой PNG");
        put("Cursor Scale", "Размер курсора");
        put("Adjust the overall size of the custom cursor in all menus.", "Настройка общего размера кастомного курсора во всех меню.");
        put("Click Pulse Animation", "Анимация пульса при клике");
        put("Subtle spring scale & accent click ripple when pressing mouse buttons.", "Плавное уменьшение и пульсация акцента при нажатии кнопок мыши.");
        put("Cursor Drop Shadow & Glow", "Тень и свечение курсора");
        put("Render a soft ambient shadow behind the custom cursor.", "Отрисовывает мягкую тень и ореол позади кастомного курсора.");
        put("Follow Active Theme Accent", "Следовать акценту темы");
        put("Automatically tint vector cursor outline & glow with the active RTConfig theme accent.", "Автоматически подкрашивать контур и свечение курсора текущим акцентом темы RTConfig.");
        put("Vector & Tint", "Вектор и цвета");
        put("Cursor Primary Color", "Основной цвет курсора");
        put("Main fill color used for vector cursor styles.", "Главный цвет заливки для векторных стилей курсора.");
        put("Cursor Accent / Outline Color", "Цвет контура курсора");
        put("Outline and highlight color used when Theme Accent sync is disabled.", "Цвет обводки и подсветки, когда синхронизация с акцентом темы отключена.");
        put("Upload Custom Cursor Image", "Загрузить картинку курсора");
        put("Pick a local .png image file to use as your custom GUI mouse cursor.", "Выберите файл .png на компьютере для использования в качестве курсора мыши.");
        put("Upload PNG", "Загрузить PNG");
        put("Reset Drawn Cursor", "Сбросить нарисованный курсор");
        put("Restore the default 16x16 pixel pointer inside the Cursor Drawing Studio.", "Восстановить стандартный указатель 16x16 внутри студии рисования.");
        put("Reset Art", "Сбросить арт");
        put("Custom Art", "Свои изображения");
        put("Select Cursor Image (PNG)", "Выберите изображение курсора (PNG)");
        put("Custom PNG cursor loaded!", "Загружен кастомный PNG-курсор!");
        put("Drawn cursor art reset to default.", "Рисунок курсора сброшен по умолчанию.");
        put("Custom Cursor Studio (16x16)", "Студия кастомного курсора (16x16)");
        put("Draw pixel cursor, pick click hotspot, or choose a vector style", "Нарисуйте пиксельный курсор, задайте точку клика или выберите стиль");
        put("Live Preview (Hover here)", "Живое превью (наведите сюда)");
        put("Drawing Palette:", "Палитра для рисования:");
        put("Scale:", "Размер:");
        put("Use Drawn", "Применить рисунок");
        put("Clear", "Очистить");
        put("Drawn cursor active!", "Активен нарисованный курсор!");
        put("PNG cursor loaded!", "Загружен курсор PNG!");
        put("Canvas cleared.", "Холст очищен.");
        put("Hotspot:", "Точка клика:");
        put("Draw", "Кисть");
        put("Erase", "Ластик");

        // Badlion-style HUD / Visual / Misc Flat Grid + Profiles + Card Controls
        put("Visual", "Визуал");
        put("Misc", "Разное");
        put("ON", "ВКЛ");
        put("OFF", "ВЫКЛ");
        put("BIND", "БИНД");
        put("PRESS KEY...", "КЛАВИША...");
        put("Looks like there is nothing here. Try another search?", "Ничего не найдено. Попробуйте другой запрос.");
        put("Configuration Profiles", "Профили конфигурации");
        put("Activate", "Выбрать");
        put("Rename", "Переим.");
        put("Delete", "Удалить");
        put("Create Profile", "Создать профиль");
        put("Save Rename", "Сохранить");
        put("Profile name...", "Название профиля...");

        // 27 Flat Module Cards (Titles & Descriptions)
        put("Real-time frames per second counter.", "Счётчик кадров в секунду (FPS) в реальном времени.");
        put("Left and right click-per-second meter.", "Счётчик кликов в секунду для ЛКМ и ПКМ.");
        put("Live server latency readout in ms.", "Текущая задержка (пинг) до сервера в мс.");
        put("Compact XYZ block coordinates.", "Компактные координаты игрока (X, Y, Z).");
        put("Horizontal or full 3D speed in blocks/sec.", "Скорость движения (горизонтальная или 3D в бл/с).");
        put("Session duration, server & total hours.", "Время сессии, часы на сервере и общее время в игре.");
        put("Animated Chat & Peek", "Анимированный чат и Peek");
        put("Smooth chat slide, backdrop, copy & peek.", "Плавный чат, стиль фона, копирование и просмотр [Z].");
        put("Animated Tab & Ping", "Анимированный Tab и пинг");
        put("Tab animations, numeric ping & custom glow.", "Анимация Tab, пинг в цифрах и обводка текста.");
        put("Vanilla HUD Layout", "Макет ванильного HUD");
        put("Drag & resize Chat, Tab, Scoreboard & Hotbar.", "Перетаскивание и масштаб Чата, Tab, Скорборда и Хотбара.");
        put("Pixel-art & 16-frame animated crosshair painter.", "Редактор пиксельного прицела (до 16 кадров анимации).");
        put("Custom tint color & alpha on entity damage.", "Свой цвет и прозрачность вспышки при ударе.");
        put("Flicker-free client world time & weather.", "Клиентское время суток и погода без мерцания.");
        put("Smooth FOV Zoom", "Плавный FOV Зум");
        put("Optical FOV zoom with scroll-wheel control.", "Плавное приближение FOV с регулировкой колёсиком мыши.");
        put("Motion Blur", "Motion Blur (Размытие)");
        put("World-only accumulation FBO motion blur.", "Кинематографичное размытие движения мира через FBO.");
        put("Fullbright & HurtCam", "Яркость и NoHurtCam");
        put("Night gamma boost & no hurt camera shake.", "Максимальная яркость (Fullbright) и отключение тряски урона.");
        put("Orbit 360-degree camera in Hold or Toggle mode.", "Свободный обзор камерой на 360° (удержание или переключение).");
        put("Shader-safe block highlight & blinking pattern.", "Подсветка блока (с шейдерами) и моргающий узор на грани.");
        put("Entity Reach Overlay", "Подсветка целей в радиусе");
        put("Highlight players/mobs within melee reach.", "Подсветка 3D-модельки игроков и мобов на дистанции удара.");
        put("3D Kill Effects", "3D-эффекты убийства");
        put("Cube Shatter, Lightning & Soul Vortex FX.", "Разлёт кубиков, Молния и ударная волна, Вихрь душ.");
        put("Vector/image GUI cursor & click ripples.", "Векторный/рисованный курсор в меню и эффект клика.");
        put("Bind unlimited chat commands with cooldowns.", "Неограниченные бинды на команды и сообщения с задержкой.");
        put("Keybind Auto-GG", "Auto-GG по бинду");
        put("Send GG instantly via Forge keybind.", "Мгновенная отправка GG в чат нажатием одной клавиши.");
        put("Mention Highlight", "Подсветка упоминаний");
        put("Glow IGN/keyword mentions & toast alerts.", "Подсветка вашего ника/слова в чате и уведомление.");
        put("CPS Peak Alert", "Оповещение о пике CPS");
        put("Notify when hitting your peak CPS target.", "Уведомление при достижении заданного порога CPS.");
        put("FPS & Render Optimizer", "Оптимизация FPS и рендера");
        put("Low Fire, No Vignette/Portal, FPS Cap & RAM.", "Низкий огонь, без виньетки/портала, лимит FPS и чистка RAM.");
        put("Custom Main Menu", "Своё Главное меню");
        put("Grid-snapped Main Menu studio & wallpaper.", "Редактор кнопок Главного меню с сеткой и обоями.");

        // Zoom Scroll, Motion Blur, Session Modes & Hud Base Options
        put("Mouse Wheel Magnification", "Кратность зума колёсиком мыши");
        put("Adjust zoom magnification with the mouse wheel while holding Zoom (locks hotbar slot).", "Регулирует кратность зума колёсиком при удержании клавиши (блокирует прокрутку хотбара).");
        put("Min Scroll FOV", "Мин. FOV (макс. приближение)");
        put("Closest zoom FOV reachable via mouse wheel.", "Минимальный угол обзора при максимальном приближении колёсиком.");
        put("Max Scroll FOV", "Макс. FOV (отдаление)");
        put("Widest zoom FOV reachable when scrolling back out.", "Максимальный угол обзора при отдалении колёсиком.");
        put("Smooth world-only camera motion blur rendered via an accumulation FBO before the HUD.", "Плавное размытие движения только игрового мира через FBO до отрисовки HUD.");
        put("Motion Blur Strength", "Сила Motion Blur (%)");
        put("Controls previous-frame blending intensity for world motion blur.", "Интенсивность смешивания предыдущих кадров для эффекта Motion Blur.");
        put("Display Mode", "Режим отображения");
        put("Session + Server", "Сессия + Сервер");
        put("Session + Total", "Сессия + Всего часов");
        put("Session Only", "Только текущая сессия");
        put("Full (S | Srv | All)", "Полный (Сессия | Сервер | Всего)");
        put("Show in Chat", "Показывать в чате");
        put("Show in F3 (Debug)", "Показывать в F3");
        put("Show in GUIs", "Показывать в меню");
        put("Custom", "Своя тема");

        // Module Card Enhancements, Filters, Reset & Live Previews
        put("All", "Все");
        put("Enabled", "Включённые");
        put("Favorites", "Избранные");
        put("Bound", "С биндами");
        put("Match in settings", "Найдено в настройках");
        put("Conflict:", "Конфликт:");
        put("Reset to Default", "Сбросить по умолчанию");
        put("Live Crosshair Preview (1:1)", "Живое превью прицела (1:1)");
        put("Frames", "кадр.");
        put("Static", "Статичный");
        put("Live Motion Blur Preview", "Живое превью Motion Blur");
        put("World-Only FBO Accumulation Active", "Размытие мира через FBO активно");
        put("Disabled (Enable switch below to preview)", "Выключено (включите тумблер ниже для эффекта)");

        // Menu HUD Mode Toggle, Potion Status HUD & Forge Mod Card
        put("Use New Menu HUD", "Новый стиль меню (HUD)");
        put("Switch between the modern menu (HUD / Visual / Misc) and the classic OneConfig Mods layout", "Переключение между новым меню (HUD / Визуал / Разное) и классическим списком модов OneConfig");
        put("Potion Status", "Статус зелий");
        put("Active potion effects with timers and expiration alert.", "Активные эффекты зелий с таймерами и миганием перед концом.");
        put("Show Duration", "Показывать время");
        put("Blink When Expiring (<5s)", "Мигать перед концом (<5с)");
        put("Compact Layout", "Компактный вид");
        put("Show Ambient Beacons", "Показывать эффекты маяка");
        put("Forge Mod", "Мод Forge");
        put("3rd-Party Mod", "Сторонний мод");
        put("OneConfig Mod", "Мод OneConfig");
        put("CONFIG", "НАСТР.");
        put("FORGE", "FORGE");

        // Custom Inventory & Containers
        put("Custom Inventory", "Кастомный инвентарь");
        put("Theme-synced inventory & containers with RTConfig top bar.", "Инвентарь и сундуки в стиле конфига с шапкой RTConfig сверху.");
        put("Style & Appearance", "Стиль и оформление");
        put("Top Header (RTConfig)", "Верхняя шапка (RTConfig)");
        put("Custom Background Image", "Свой фон инвентаря");
        put("Enable Custom Inventory", "Включить кастомный инвентарь");
        put("Style Minecraft's inventory and containers to match RTConfig's theme with customizable backgrounds, slots, and top branding.", "Оформляет инвентарь и контейнеры Minecraft в стиле темы RTConfig со своим фоном, слотами и логотипом сверху.");
        put("Inventory Style Preset", "Пресет стиля инвентаря");
        put("Choose the visual theme for inventory panels (RTConfig Theme syncs live with your active UI palette).", "Выберите тему оформления инвентаря (Тема RTConfig синхронизируется с активной палитрой UI).");
        put("RTConfig Theme", "Тема RTConfig");
        put("Clean Transparent", "Чистый прозрачный");
        put("Slot Style", "Стиль слотов");
        put("Visual style for item slots inside the inventory and containers.", "Визуальный стиль ячеек предметов в инвентаре и сундуках.");
        put("Modern Dark", "Тёмный модерн");
        put("Frosted Rounded", "Матовый скруглённый");
        put("Accent Outline", "Акцентная обводка");
        put("Minimal Grid", "Минимальная сетка");
        put("Styled Containers Scope", "Область применения");
        put("Apply custom styling only to your player inventory or across all containers (chests, crafting, furnaces).", "Применять стиль только к инвентарю игрока или ко всем контейнерам (сундуки, верстак, печь).");
        put("Player Inventory Only", "Только инвентарь игрока");
        put("All Containers (Chests, etc.)", "Все контейнеры (сундуки и т.д.)");
        put("Panel Opacity (%)", "Прозрачность панели (%)");
        put("Adjust transparency of the custom inventory panel.", "Прозрачность фона панели инвентаря.");
        put("Corner Radius (px)", "Скругление углов (px)");
        put("Roundness of the inventory container corners.", "Радиус скругления углов окна инвентаря.");
        put("Custom Tint / Border Color", "Свой цвет акцента / рамки");
        put("Override the active RTConfig theme accent with a custom color for inventory highlights and borders.", "Заменить акцент активной темы своим цветом для рамки и свечения инвентаря.");
        put("Inventory Accent / Tint", "Цвет акцента инвентаря");
        put("Custom RGBA color used for inventory borders, glows, and slot accents.", "Пользовательский цвет для рамок, свечения и подсветки слотов.");
        put("Darken Screen Backdrop", "Затемнение фона экрана");
        put("Apply a smooth themed dim behind the open inventory instead of the harsh vanilla gradient.", "Плавное тематическое затемнение мира позади открытого инвентаря вместо стандартного градиента.");
        put("Screen Dim Opacity (%)", "Сила затемнения фона (%)");
        put("Controls how dark the world looks behind the open inventory.", "Управляет степенью затемнения игры позади инвентаря.");
        put("Adaptive Container Labels", "Адаптивный цвет надписей");
        put("Automatically adapt dark gray labels (Crafting, Chest, Inventory) to stay crisp on dark or light themes.", "Автоматически меняет тёмно-серые надписи (Создание, Сундук, Инвентарь), чтобы они чётко читались.");
        put("RTConfig Top Brand Header", "Верхняя шапка RTConfig");
        put("Show the Badlion-style RTConfig logo and name bar above the inventory with a quick settings button.", "Показывает аккуратную плашку с логотипом и названием RTConfig над инвентарём и кнопкой быстрых настроек.");
        put("Top Header Style", "Стиль верхней шапки");
        put("Choose how the RTConfig brand bar is displayed above your inventory.", "Внешний вид верхней плашки RTConfig над инвентарём.");
        put("Sleek Pill", "Плавная пилюля (Badlion)");
        put("Attached Header", "Слитный заголовок");
        put("Minimal Floating", "Минималистичная");
        put("Choose Inventory Background", "Выбрать фон инвентаря");
        put("Pick a local .png, .jpg, or animated .gif image to display inside your inventory panel.", "Выберите локальную картинку .png, .jpg или анимированный .gif для фона инвентаря.");
        put("Choose Image", "Выбрать файл");
        put("Clear Inventory Background", "Убрать фон инвентаря");
        put("Remove the custom background image from the inventory panel.", "Удалить пользовательское изображение фона инвентаря.");
        put("Custom Image Opacity (%)", "Прозрачность картинки (%)");
        put("Adjust brightness/opacity of your custom inventory wallpaper.", "Яркость и прозрачность вашего изображения внутри инвентаря.");

        // Main Menu 2.0, 360° Panorama & Universal Custom Menus
        put("Universal Menus", "Меню везде");
        put("Custom Menus Everywhere", "Кастомные меню везде");
        put("Restyle Singleplayer, Multiplayer, Options, Pause Menu, Controls, and Mod lists with animated RTConfig glass UI.", "Оформляет все меню игры (Миры, Серверы, Настройки, Пауза, Управление, Моды) в анимированном стиле RTConfig.");
        put("Smooth Menu Animations", "Плавные анимации меню");
        put("Animate screen openings, menu cards, buttons, and hover highlights across Minecraft screens.", "Анимации открытия окон, карточек, кнопок и наведения во всех меню Minecraft.");
        put("Submenu Backdrop Dim (%)", "Затемнение фона подменю (%)");
        put("Control background darkening behind Singleplayer, Multiplayer, Options, and Pause menus.", "Регулирует плотность фона позади меню миров, серверов, настроек и паузы.");
        put("360° Moving Panorama", "Живая 360° панорама");
        put("Render a true 3D perspective 360-degree rotating panorama as the menu background.", "Настоящая объёмная 3D-панорама с обзором 360° на фоне меню.");
        put("Panorama Style", "Стиль 360° панорамы");
        put("Choose between classic 6-face Minecraft/ResourcePack 360° skybox or RTConfig 360° Nether Panorama.", "Выбор между классической 360° панорамой Minecraft/Ресурспака или 360° панорамой Нижнего мира RTConfig.");
        put("Vanilla / ResourcePack 360°", "Ваниль / Ресурспак 360°");
        put("360° Nether Panorama", "360° Панорама Незера");
        put("Panorama Rotation Speed", "Скорость вращения 360°");
        put("Adjust the continuous 360° horizontal rotation speed.", "Регулирует скорость плавного вращения 360° панорамы.");
        put("Open Account Switcher (IAS)", "Менеджер аккаунтов (IAS)");
        put("Manage cracked and Microsoft OAuth accounts with instant runtime session switching.", "Управление Offline и Microsoft аккаунтами со сменой сессии без перезапуска.");
        put("Open Accounts", "Аккаунты");
        put("Pick a static wallpaper (.png/.jpg) or animated .gif background for your Minecraft menus.", "Выберите картинку (.png/.jpg) или анимированный .gif для фона меню.");
        put("Reset custom wallpaper back to the 360° panorama or RTConfig dark gradient.", "Сбрасывает обои обратно на 360° панораму или тёмный градиент RTConfig.");
        put("Overlay scrim opacity above your main menu background.", "Плотность тёмного наложения поверх фона главного меню.");

        // Upgraded HUD Card Styles, Title Formatting & Per-HUD Features
        put("HUD Card Style", "Стиль карточки HUD");
        put("Classic Solid", "Классический сплошной");
        put("Frosted Glass", "Матовое стекло");
        put("Dark Gradient", "Тёмный градиент");
        put("Neon Glow", "Неоновое свечение");
        put("Left Accent Bar", "Левая акцентная полоса");
        put("Drop Shadow", "Тень под карточкой");
        put("Split Title & Value Color", "Раздельный цвет заголовка и значения");
        put("Title Follows Theme Accent", "Заголовок в цвет акцента темы");
        put("Custom Title Color", "Свой цвет заголовка");
        put("Color-Code FPS", "Цветовая индикация FPS");
        put("Show Indicator Dot", "Индикаторная точка");
        put("Highlight Active Clicks", "Подсветка активных кликов");
        put("Color-Code Ping", "Цветовая индикация пинга");
        put("Show Signal Dot", "Точка сигнала пинга");
        put("Show Facing Direction", "Показывать направление (С/Ю/З/В)");
        put("Show Nether Coords", "Координаты Незера / Обычного мира");
        put("Speed Unit", "Единицы скорости");
        put("Blocks/s (b/s)", "Блоков/с (b/s)");
        put("km/h", "км/ч");
        put("Show Duration Bar", "Полоска оставшегося времени");
        put("Show Pill Badges", "Пилюли для таймеров");
        put("Minecraft Cobblestone", "Майнкрафт (Булыжник)");
        put("Cobblestone, mossy stone & dirt", "Булыжник, замшелый камень и земляной фон");
        put("Minecraft Stone", "Майнкрафт (Камень)");
        put("Minecraft Cobble", "Булыжник Майнкрафт");

        // Style Overhaul, Unified Buttons, Full RGB, Fully Transparent & Profiles
        put("Style & Buttons", "Стиль и Кнопки");
        put("Button Settings", "Настройки кнопок");
        put("Single Button Color", "Один цвет для всех кнопок");
        put("All menu & action buttons share one unified color", "Все кнопки меню и действий используют единый цвет");
        put("Button Color", "Цвет кнопок");
        put("Preview", "Превью");
        put("Button Preview", "Пример кнопки");
        put("Resolution", "Размер кнопок");
        put("Compact", "Компактные");
        put("Standard", "Стандарт");
        put("Wide", "Широкие");
        put("Corners", "Скругление");
        put("4px", "4px");
        put("7px", "7px");
        put("Pill", "Овал");
        put("Reset Theme", "Сбросить тему");
        put("Minimal crimson dark", "Минималистичная красно-чёрная");
        put("Obsidian Mono", "Обсидиан Моно");
        put("Pure charcoal & white", "Чистый тёмно-серый и белый");
        put("Cobalt Minimal", "Кобальт Минимал");
        put("Crisp sapphire slate", "Чёткий сапфировый тёмный");
        put("Amethyst Glass", "Аметист Стекло");
        put("Soft violet frosted", "Мягкий фиолетовый тон");
        put("Nordic Emerald", "Северный Изумруд");
        put("Deep forest teal", "Глубокий хвойный изумруд");
        put("Daylight Crisp", "Дневная Чистая");
        put("Clean light paper", "Минималистичная светлая тема");
        put("Full RGB", "Полный RGB");
        put("Live full-spectrum RGB", "Живой спектр RGB-перелива");
        put("Live rainbow spectrum", "Живая RGB-радуга");
        put("Fully Transparent", "Полностью прозрачный");
        put("Clear crystal overlay", "Полностью прозрачное стекло");
        put("Pure 0% transparent", "Полностью прозрачный (0%)");
        put("Save Now", "Сохранить");
        put("Clone Current", "Копия текущего");
        put("Profile saved!", "Профиль сохранён!");
        put("Active & auto-saved", "Активен и сохранён");
        put("HUD Theme Preset", "Стиль всех HUD");

        // Crosshair Studio 30/60/120 & Multi-color
        put("Open the multi-color pixel & frame-animation studio (15x15, 30x30, 60x60, 120x120 and up to 16 frames).", "Открывает студию попиксельной и покадровой рисовки прицела (15x15, 30x30, 60x60, 120x120 и до 16 кадров).");
        put("Choose canvas resolution for drawing your crosshair (15x15, 30x30, 60x60, or 120x120).", "Выбор разрешения сетки прицела (15x15, 30x30, 60x60 или 120x120).");
        put("15x15 (Vanilla)", "15x15 (Ваниль)");
        put("30x30 (HD)", "30x30 (HD)");
        put("60x60 (Ultra)", "60x60 (Ultra)");
        put("120x120 (Pro)", "120x120 (Pro)");
        put("1.0x matches default Minecraft pixel density (0.5x recommended for 30x30, 0.25x for 60x60/120x120 HD).", "1.0x соответствует ванильной плотности (для 30x30 рекомендуется 0.5x, для 60x60/120x120 — 0.25x).");
        put("Replace the vanilla crosshair with your own custom multi-color pixel-art or animated crosshair.", "Заменяет стандартный прицел на ваш цветной пиксель-арт или анимированный прицел.");
        put("Default color used for dynamic pixels when Vanilla Color Inversion is turned off.", "Базовый цвет для динамических пикселей, если отключена инверсия цвета.");
        put("Draw a crisp 1px dark outline around colored crosshair pixels.", "Рисует чёткую тёмную обводку 1px вокруг пикселей прицела.");

        // Custom Hand / Viewmodel
        put("Custom Hand / Viewmodel", "Кастомная рука / Viewmodel");
        put("3D hand & item X/Y/Z offset, scale, rotation & swing speed.", "Смещение X/Y/Z, размер, поворот предметов и скорость взмаха руки от 1-го лица.");
        put("Viewmodel", "Вид руки (Viewmodel)");
        put("Hand & Item Position", "Позиция руки и предмета");
        put("Rotation & Swing", "Поворот и взмах");
        put("Enable Custom Hand / Viewmodel", "Включить кастомный Viewmodel");
        put("Customize 3D first-person hand & held item offset, scale, rotation, and swing speed.", "Настраивает смещение, масштаб, поворот предмета в руке и скорость удара.");
        put("Hand Offset X", "Смещение руки X");
        put("Horizontal position of your hand and held item (-left / +right).", "Сдвиг руки по горизонтали (-влево / +вправо).");
        put("Hand Offset Y", "Смещение руки Y");
        put("Vertical position of your hand and held item (-down / +up).", "Сдвиг руки по вертикали (-вниз / +вверх).");
        put("Hand Offset Z", "Смещение руки Z");
        put("Depth position of your hand and held item (-closer / +further).", "Глубина руки и предмета (-ближе / +дальше).");
        put("Hand Scale", "Размер руки и предмета");
        put("Overall 3D size multiplier of held items and first-person hand.", "Общий множитель 3D-размера руки и предмета в первом лице.");
        put("Rotation X (Pitch)", "Поворот X (Наклон)");
        put("Pitch angle adjustment for held items in first person.", "Угол наклона предмета в руке (вверх/вниз).");
        put("Rotation Y (Yaw)", "Поворот Y (Поворот)");
        put("Yaw angle adjustment for held items in first person.", "Угол поворота предмета влево/вправо.");
        put("Rotation Z (Roll)", "Поворот Z (Крен)");
        put("Roll tilt adjustment for held items in first person.", "Угол крена предмета в руке.");
        put("Swing Speed", "Скорость взмаха руки");
        put("Adjust hand swing animation speed multiplier.", "Множитель скорости анимации взмаха руки.");

        // Chunk Animator
        put("Chunk Animator", "Анимация чанков");
        put("Smooth easing entrance animation for newly loaded chunks.", "Плавный вылет и появление новых чанков мира вместо резкого скачка.");
        put("Enable Chunk Animator", "Включить анимацию чанков");
        put("Smoothly animate newly loaded world chunks gliding into place instead of popping in.", "Плавно анимирует появление прогруженных чанков вместо резкого появления.");
        put("Animation Direction", "Направление анимации");
        put("Direction newly loaded chunks slide in from.", "Откуда выезжают новые чанки.");
        put("From Below", "Снизу вверх");
        put("From Above", "Сверху вниз");
        put("From Player", "От игрока");
        put("Horizontal Slide", "Горизонтально сбоку");
        put("Chunk Easing", "Плавность чанков");
        put("Easing curve applied to chunk appearance animations.", "Кривая ускорения/замедления для анимации чанков.");
        put("Animation Duration (ms)", "Длительность анимации (мс)");
        put("Duration of the chunk entrance animation in milliseconds.", "Время анимации появления чанка в миллисекундах.");
        put("Slide Distance (Blocks)", "Дистанция вылета (блоков)");
        put("Starting offset distance in blocks when a chunk begins animating.", "Начальное смещение в блоках при старте анимации чанка.");

        // Custom Scoreboard
        put("Custom Scoreboard", "Кастомный скорборд");
        put("Theme-synced sidebar backdrop, opacity & hide red numbers.", "Стильный фон бокового табло в стиле темы и скрытие красных цифр.");
        put("Scoreboard", "Скорборд");
        put("Scoreboard Style", "Стиль скорборда");
        put("Enable Custom Scoreboard", "Включить кастомный скорборд");
        put("Replace the vanilla sidebar scoreboard with a sleek theme-synced backdrop and cleaner formatting.", "Заменяет стандартный скорборд на стильное табло в цвет темы RTConfig.");
        put("Scoreboard Background Style", "Стиль фона скорборда");
        put("Choose Vanilla, transparent Clear, Liquid Glass, Frosted Glass, RTConfig Dark, Neon, or Full RGB.", "Выбор фона: ванильный, прозрачный, жидкое/матовое стекло, тёмный, неон или RGB.");
        put("Scoreboard Opacity (%)", "Прозрачность скорборда (%)");
        put("Adjust backdrop intensity for custom scoreboard styles.", "Настраивает плотность подложки кастомного скорборда.");
        put("Hide Red Numbers", "Скрыть красные цифры");
        put("Hide the default red score numbers on the right side of the scoreboard.", "Убирает стандартные красные числа справа в скорборде.");
        put("Scoreboard Text Shadow", "Тень текста скорборда");
        put("Render crisp drop shadow behind scoreboard text.", "Отображать тень позади строк скорборда.");
        put("Scoreboard Accent Header", "Акцентная полоса сверху");
        put("Draw a thin active theme accent stripe along the top of the scoreboard card.", "Рисует тонкую полоску активного цвета темы над скорбордом.");

        // Screenshot Viewer
        put("Screenshot Viewer", "Галерея скриншотов");
        put("In-game screenshot gallery, zoom, delete & clipboard copy.", "Просмотр скриншотов в игре, зум, удаление и копирование в буфер обмена.");
        put("Screenshots", "Скриншоты");
        put("Screenshot Toast & Clipboard", "Уведомление и буфер скриншотов");
        put("Show modern toast notifications when capturing screenshots (F2).", "Показывать красивое уведомление при сохранении скриншота (F2).");
        put("Auto-Copy Screenshot to Clipboard", "Авто-копировать в буфер обмена");
        put("Automatically copy every new F2 screenshot image to your OS clipboard.", "Автоматически копирует каждый новый скриншот (F2) в буфер обмена ОС.");
        put("Screenshot Gallery Keybind", "Клавиша галереи скриншотов");
        put("Open the in-game RTConfig Screenshot Viewer & Manager.", "Клавиша для быстрого открытия галереи скриншотов RTConfig.");
        put("Open Screenshot Viewer", "Открыть галерею скриншотов");
        put("Browse, zoom, copy to clipboard, or delete screenshots inside Minecraft.", "Просмотр, увеличение, копирование фото в буфер и удаление снимков прямо в игре.");
        put("Open Gallery", "Открыть галерею");

        // Better Loading Screen
        put("Better Loading Screen", "Стильный экран загрузки");
        put("Themed splash screen, world-load progress bar & tips.", "Красивый экран запуска, анимированная полоса загрузки и советы.");
        put("Loading Screen", "Экран загрузки");
        put("Replace the plain Mojang splash and world-loading banner with a sleek themed RTConfig screen.", "Заменяет стандартный экран Mojang и загрузки мира на стильный экран RTConfig.");
        put("Show Loading Tips", "Показывать советы при загрузке");
        put("Display helpful PvP & RTConfig shortcut tips on world loading and connection screens.", "Отображает полезные подсказки RTConfig на экранах подключения и загрузки мира.");
        put("Animated Accent Progress Bar", "Анимированная полоса загрузки");
        put("Render an animated accent progress stripe while connecting or loading terrain.", "Рисует плавную акцентную полосу прогресса во время подключения к серверу.");

        // Separate Chat & Tab controls + Hide HUD / Chat / Tab
        put("Chat & Tab", "Чат и Таб");
        put("Hide HUD", "Скрыть HUD");
        put("Temporarily hide all OneConfig & RTConfig HUD modules in-game while keeping HUD editor intact.", "Скрывает все HUD-модули в игре (не мешает настройке в редакторе HUD).");
        put("Hide Chat", "Скрыть чат");
        put("Completely hide the in-game chat box and incoming messages on screen.", "Полностью скрывает окно чата в игре.");
        put("Hide Tab", "Скрыть таб (Tab)");
        put("Completely suppress rendering of the player list (Tab) overlay.", "Полностью скрывает список игроков (Tab) в игре.");
        put("Move & Resize Tab (Edit HUD)", "Переместить и изменить Таб (Edit HUD)");
        put("Open interactive Edit-HUD editor to drag or scale the Tab list cleanly.", "Открывает редактор HUD для перетаскивания и масштаба списка игроков (Tab).");

        // Bedwars Resources HUD, Inventory Slot Hover Highlight & TextHud Standards
        put("Bedwars Resources", "Ресурсы Bedwars");
        put("Track Iron, Gold, Diamond & Emerald counts in your inventory.", "Счётчик железа, золота, алмазов и изумрудов в инвентаре.");
        put("Horizontal Layout", "Горизонтально");
        put("Show Item Icons", "Показывать иконки предметов");
        put("Hide Zero Counts", "Скрывать нулевые значения");
        put("Show Resource Labels", "Показывать подписи ресурсов");
        put("Slot Hover Highlight", "Выделение слота при наведении");
        put("Customize the hover highlight drawn on the inventory slot under your cursor.", "Настраивает подсветку слота инвентаря под курсором.");
        put("Vanilla Translucent", "Ванильное выделение");
        put("Classic White Frame", "Классическая белая рамка");
        put("Soft Tint Fill", "Мягкая заливка");
        put("Accent Outline & Glow", "Контур акцента и свечение");
        put("Corner Brackets", "Угловые скобки");
        put("Neon Underline", "Неоновая полоса снизу");
        put("Hover Follows Theme Accent", "Цвет выделения из темы");
        put("Match slot hover highlights with your active RTConfig theme accent color.", "Синхронизирует подсветку слота с цветом акцента темы RTConfig.");
        put("Slot Hover Color", "Цвет выделения слота");
        put("Custom RGBA color used for inventory slot hover highlights.", "Свой цвет RGBA для подсветки слота инвентаря при наведении.");
        put("Pick a local .png, .jpg, .jpeg, .gif, .bmp, or .tga image to display inside your inventory panel.", "Выберите локальное изображение (.png, .jpg, .gif, .bmp, .tga) для фона инвентаря.");
        put("Text Color", "Цвет текста");
        put("Text Type", "Стиль текста");
        put("No Shadow", "Без тени");
        put("Shadow", "Тень");
        put("Full Shadow", "Обводка");

        // Fast Buy, Hit Delay Fix & MouseTweaks
        put("Fast Buy", "Быстрая покупка (Fast Buy)");
        put("Hold-to-buy in Bedwars shops with an exact block count limit.", "Быстрый закуп в магазине Bedwars зажатием кнопки с точным лимитом блоков.");
        put("Enable Fast Buy", "Включить быструю покупку");
        put("Hold a customizable keybind (default Shift + LMB) over a Bedwars shop slot to purchase repeatedly without clicking.", "Удерживайте бинд (по умолчанию Shift + ЛКМ) на предмете в магазине Bedwars для автопокупки без кликов.");
        put("Fast Buy Hold Bind", "Бинд быстрой покупки");
        put("Hold this key or mouse combo over a shop item to continuously purchase it.", "Зажмите эту клавишу или комбинацию с мышью на слоте магазина для покупки.");
        put("Require Shift Key", "Требовать зажатый Shift");
        put("Also require holding Shift when using a custom single-button bind without Shift.", "Дополнительно требовать Shift, если вы поставили одиночный бинд без Shift.");
        put("Shop Detection", "Определение магазина");
        put("Choose whether Fast Buy triggers only in detected Bedwars shops or in any chest container.", "Работать только в распознанных меню магазина Bedwars или в любом сундуке.");
        put("Smart Shop Detection", "Умный поиск магазина");
        put("Any Chest GUI", "Любой сундук (GUI)");
        put("Shop Click Packet", "Тип клика при покупке");
        put("Click mode sent when Fast Buy purchases an item from the shop.", "Какой клик отправляется серверу при покупке предмета в магазине.");
        put("Left Click (Normal)", "Обычный ЛКМ");
        put("Shift + Left Click", "Shift + ЛКМ");
        put("Purchase Delay (ms)", "Интервал покупки (мс)");
        put("Delay in milliseconds between consecutive automatic purchases while holding the bind.", "Задержка в миллисекундах между автоматическими покупками при удержании.");
        put("Show Shop Cap Overlay", "Индикатор лимита в магазине");
        put("Show a compact counter above chest shops displaying your current blocks vs target limit.", "Показывает компактный счётчик купленных блоков / лимита прямо у окна магазина.");
        put("Block Limit (Exact Count)", "Точный лимит блоков");
        put("Enable Exact Block Limit", "Ограничение точного числа блоков");
        put("Stop purchasing blocks once your inventory (including in-flight packets) reaches the exact target limit.", "Останавливает закуп блоков ровно на заданном количестве (с учётом пинга и отправленных кликов).");
        put("Target Max Blocks", "Максимум блоков (Лимит)");
        put("Exact target number of blocks to buy (e.g., 64 for 1 stack, 32, or 48).", "Точное целевое количество блоков при закупе (например: 64 = 1 стак, 32, 48).");
        put("Block Count Mode", "Режим подсчёта блоков");
        put("Count only blocks of the same Bedwars family (wool, clay, glass, planks) or all building blocks.", "Считать только блоки выбранного типа (шерсть/глина/стекло/доски) или все строительные блоки.");
        put("Same Block Type", "Тот же тип блока");
        put("All Building Blocks", "Все строительные блоки");
        put("Prevent Overbuying", "Запретить покупку сверх лимита");
        put("Stop before purchasing if adding the next bundle would exceed your Target Max Blocks limit.", "Остановиться до покупки, если следующий пак блоков превысит выбранный максимум.");
        put("Non-Block Item Cap (0 = Off)", "Лимит не-блоков (0 = без лимита)");
        put("Optional maximum count for non-block items (0 = unlimited).", "Необязательный лимит для остальных предметов (0 = не ограничивать).");

        put("Hit Delay Fix", "Фикс задержки удара (HitDelayFix)");
        put("Fixes the 1.8.9 10-tick leftClickCounter hit delay after missing a swing (HitDelayFix).", "Исправляет баг задержки атаки leftClickCounter в 1.8.9 после промаха по воздуху или блоку.");
        put("Enable Hit Delay Fix", "Включить фикс задержки удара");
        put("Fixes the 1.8.9 leftClickCounter bug so missing an attack never causes a 10-tick delay on the next hit.", "Исправляет баг leftClickCounter в 1.8.9, чтобы промах не вызывал задержку 10 тиков на следующий удар.");
        put("Reset on Air Miss", "Сброс при промахе по воздуху");
        put("Reset leftClickCounter to 0 immediately after swinging at air (MISS).", "Сбрасывает leftClickCounter в 0 сразу после взмаха по воздуху.");
        put("Reset on Block Miss", "Сброс при ударе по блоку");
        put("Reset leftClickCounter to 0 when hitting a block so switching to an enemy registers immediately.", "Сбрасывает leftClickCounter в 0 при ударе по блоку для мгновенного удара при переводе на врага.");
        put("Clear Delay Before Attack", "Снимать задержку перед ударом");
        put("Clear any remaining leftClickCounter before processing clickMouse so rapid clicks never get dropped.", "Очищает остаток leftClickCounter перед clickMouse, чтобы быстрые клики не пропадали.");

        put("MouseTweaks", "MouseTweaks (Инвентарь)");
        put("Shift+LMB drag, scroll wheel quick-move, and Shift+RMB mass transfer in containers.", "Перетаскивание Shift+ЛКМ, быстрый перенос колёсиком мыши и массовый перенос Shift+ПКМ в меню.");
        put("Enable MouseTweaks", "Включить MouseTweaks");
        put("Client-side inventory container QoL tweaks without altering combat or PvP mouse handling.", "Клиентские улучшения управления инвентарём (только в окнах контейнеров, без влияния на PvP).");
        put("Shift + LMB Drag", "Перетаскивание Shift + ЛКМ");
        put("Hold Shift and Left Click while dragging across slots to quick-move each hovered stack.", "Зажмите Shift + ЛКМ и ведите курсор по слотам для быстрого перемещения каждого стака.");
        put("Scroll Wheel Quick Move", "Перемещение колёсиком мыши");
        put("Hover over an inventory or chest slot and scroll the mouse wheel to quickly move items.", "Наведите курсор на слот и прокрутите колёсико мыши для быстрого перемещения предметов.");
        put("Wheel Transfer Mode", "Режим колёсика мыши");
        put("Choose how scrolling moves items when hovering a slot.", "Как именно колёсико перемещает предметы при наведении на слот.");
        put("Quick-Move Stack (Any Scroll)", "Перенести стак (в любую сторону)");
        put("Directional Push / Pull (Stack)", "Направленный перенос стака (Вверх/Вниз)");
        put("1 Item per Scroll", "По 1 предмету за прокрутку");
        put("Invert Scroll Direction", "Инвертировать колёсико");
        put("Reverse the mouse wheel push/pull direction.", "Меняет направление переноса колёсиком мыши на противоположное.");
        put("Shift + RMB Mass Transfer", "Массовый перенос Shift + ПКМ");
        put("Hold Shift and Right Click an item to transfer all matching stacks from that inventory section.", "Зажмите Shift + ПКМ по предмету, чтобы сразу перенести все одинаковые стаки из этого раздела.");
        put("Shift + RMB Drag", "Протяжка Shift + ПКМ");
        put("Hold Shift and Right Click while dragging across slots to quick-move each hovered item.", "Зажмите Shift + ПКМ и ведите по слотам для быстрого переноса предметов под курсором.");
        put("Match Item NBT / Enchants", "Учитывать NBT и зачарования");
        put("Require matching NBT tags and enchantments when mass-transferring stacks with Shift + RMB.", "При массовом переносе Shift + ПКМ переносить только предметы с совпадающими зачарованиями и NBT.");
        put("Work Inside Player Inventory", "Работать внутри инвентаря игрока");
        put("Allow MouseTweaks between your hotbar and main inventory when no chest is open.", "Разрешить перенос между хотбаром и инвентарём, когда не открыт сундук.");

        // CustomSkinLoader & Capes
        put("CustomSkinLoader", "CustomSkinLoader (Скины)");
        put("Prism-style Skin & Cape Manager: change your skin and cape via username or PNG.", "Менеджер скинов и плащей в стиле Prism: выбор по нику, PNG и плащи.");
        put("Skin & Cape Manager (Prism UI)", "Менеджер скинов и плащей (Prism)");
        put("Open the interactive 3D Prism-style Skin & Cape Manager with saved profiles and PNG preview.", "Открывает интерактивный 3D-менеджер скинов и плащей с сохранёнными профилями.");
        put("Open Skin Menu", "Открыть менеджер");
        put("Capes & Model", "Плащи и модель");
        put("Enable Custom Cape", "Включить свой плащ");
        put("Apply a custom Mojang, OptiFine, or local .png cape alongside your skin.", "Устанавливает свой плащ из Mojang, OptiFine или локального .png файла.");
        put("Cape Source", "Источник плаща");
        put("Choose where to load your custom cape from.", "Выберите откуда загружать плащ для персонажа.");
        put("None", "Нет");
        put("Mojang Cape", "Плащ Mojang");
        put("OptiFine Cape", "Плащ OptiFine");
        put("Custom PNG File", "Свой PNG-файл");
        put("Upload Custom Cape (.png)", "Загрузить свой плащ (.png)");
        put("Choose a local 64x32 or HD cape .png image from your computer.", "Выбрать локальный .png файл плаща (64x32 или HD) с компьютера.");
        put("Choose Cape PNG", "Выбрать плащ PNG");
        put("Change your skin visually by licensed username or custom .png file.", "Визуальная смена скина по лицензионному нику или из своего .png файла.");
        put("Skin Changer", "Смена скина");
        put("Model & Scope", "Модель и область");
        put("Enable CustomSkinLoader", "Включить CustomSkinLoader");
        put("Visually change your Minecraft skin by licensed username or a custom .png skin file (client-side).", "Визуально меняет скин в игре по лицензионному нику Minecraft или через загруженный .png файл (на клиенте).");
        put("Skin Source", "Источник скина");
        put("Load skin from a licensed Minecraft username or from a local .png skin file.", "Загружать скин с лицензионного аккаунта по нику или из локального .png файла.");
        put("Licensed Username", "Ник с лицензией");
        put("Minecraft nickname of any licensed account to apply its skin visually.", "Ник любого лицензионного игрока Minecraft, скин которого нужно поставить визуально.");
        put("Apply Username Skin", "Применить скин по нику");
        put("Download and apply the skin for the entered Minecraft username immediately.", "Скачивает и сразу применяет скин указанного лицензионного ника.");
        put("Apply Skin", "Применить");
        put("Upload Custom Skin (.png)", "Загрузить свой скин (.png)");
        put("Choose a local 64x64 or 64x32 skin .png image from your computer.", "Выбрать локальный .png файл скина (64x64 или 64x32) с компьютера.");
        put("Choose PNG", "Выбрать PNG");
        put("Arm Model", "Модель рук");
        put("Select Classic (Steve 4px), Slim (Alex 3px), or Auto-detect from skin metadata.", "Выберите тип рук: Классика (Стив 4px), Тонкие (Алекс 3px) или Автоопределение.");
        put("Auto (Detect)", "Авто (Определить)");
        put("Classic (Steve)", "Классика (Steve)");
        put("Slim (Alex)", "Тонкие (Alex)");
        put("Apply Skin To", "Применять скин для");
        put("Apply the custom skin only to yourself or override all visible players.", "Менять скин только себе или всем видимым игрокам.");
        put("Self Only", "Только себе");
        put("All Players", "Всем игрокам");
        put("Reset / Clear Custom Skin", "Сбросить скин");
        put("Disable the custom skin override and restore the original player skin.", "Отключить замену и вернуть оригинальный скин игрока.");
        put("Reset Skin", "Сбросить");

        // Potion Status Indicator Modes
        put("Effect Indicator", "Обозначение эффекта");
        put("How each potion effect badge is rendered next to its name and timer.", "Как отображается значок эффекта рядом с его названием и таймером.");
        put("Potion Icon", "Иконка зелья");
        put("Colored Dot", "Цветная точка");
        put("Effect Letter", "Буква эффекта");
        put("Text Format", "Текстовый формат");
        put("Custom Image", "Своя картинка");
        put("Text Format Style", "Формат текста значка");
        put("Token format displayed when Effect Indicator is set to Text Format.", "Шаблон значка, отображаемый при выборе «Текстовый формат».");
        put("Custom Indicator Text", "Свой текст значка");
        put("Custom symbol or short label shown when Text Format is set to Custom Text.", "Свой символ или короткая подпись при выборе «Свой текст».");
        put("Custom Indicator Image", "Своя картинка значка");
        put("Upload Custom Indicator (.png)", "Загрузить свою картинку (.png)");
        put("Choose a PNG image file to display next to every active potion effect.", "Выберите PNG-картинку для отображения рядом с каждым эффектом зелья.");
        put("Clear Indicator Image", "Очистить картинку");
        put("Remove the uploaded custom potion indicator image.", "Удаляет загруженную картинку обозначения эффекта.");
        put("Live Potion Status Preview", "Живой предпросмотр Potion Status");

        // Mini-Game Arcade
        put("Mini-Game Arcade", "Мини-игра (Аркада)");
        put("Mini-Game", "Мини-игра");
        put("Play Tetris, Ping-Pong (Bot & MP), Flappy Bird & Snake with themes and SFX.", "Играйте в Тетрис, Пинг-Понг (бот и мультиплеер), Flappy Bird и Змейку с темами и звуками.");
        put("Enable Mini-Game", "Включить мини-игру");
        put("Play built-in arcade mini-games (Tetris, Ping-Pong, Flappy Bird, Snake) while waiting for Bedwars to start or anytime.", "Встроенные мини-игры (Тетрис, Пинг-Понг, Flappy Bird, Змейка) для ожидания запуска Bedwars и свободной игры.");
        put("Open Mini-Game Keybind", "Клавиша открытия мини-игры");
        put("Press this keybind in-game to open or close the RTConfig Mini-Game Arcade.", "Нажмите эту клавишу в игре, чтобы открыть или закрыть окно мини-игр.");
        put("Default Mini-Game", "Мини-игра по умолчанию");
        put("Select which mini-game opens first in the arcade window.", "Какая мини-игра открывается первой при запуске аркады.");
        put("Tetris", "Тетрис");
        put("Ping-Pong", "Пинг-Понг");
        put("Flappy Bird", "Flappy Bird");
        put("Snake", "Змейка");
        put("Arcade Sound Effects", "Звуковые эффекты");
        put("Play tactile Minecraft sound effects on jumps, line clears, hits, and scores.", "Воспроизводить звуковые эффекты при прыжках, очистке линий и голах.");
        put("Tetris Ghost Piece", "Тень фигуры в Тетрисе");
        put("Show a translucent landing outline at the bottom for the active Tetris piece.", "Показывать контур приземления текущей фигуры внизу поля.");
        put("Ping-Pong Bot Difficulty", "Сложность бота (Пинг-Понг)");
        put("AI reaction speed and precision when playing Ping-Pong against the Bot.", "Скорость реакции и точность бота в Пинг-Понге.");
        put("Easy", "Лёгкая");
        put("Medium", "Средняя");
        put("Hard", "Сложная");
        put("Arcade Color Theme", "Цветовая тема аркады");
        put("Choose a color theme preset for mini-game boards and elements, or Custom.", "Выберите готовую цветовую палитру мини-игр или Свои цвета.");
        put("Appearance & Theme", "Оформление и темы");
        put("Custom Arena Background", "Свой цвет фона арены");
        put("Custom Primary Element Color", "Основной цвет элементов");
        put("Custom Secondary Highlight", "Цвет акцента и подсветки");
        put("Snake Wrap Walls", "Сквозь стены в Змейке");
        put("Pass through arena borders instead of crashing when playing Snake.", "Змейка проходит сквозь границы арены на другую сторону вместо проигрыша.");
        put("Bedwars Lobby Integration", "Интеграция с лобби Bedwars");
        put("Detect Bedwars Waiting Lobby", "Определять ожидание в Bedwars");
        put("Automatically detect when a Bedwars pre-game waiting lobby or countdown is active.", "Автоматически распознаёт лобби ожидания и таймер запуска игры в Bedwars.");
        put("Show Lobby Quick Prompt", "Подсказка в лобби Bedwars");
        put("Show a compact HUD pill with your mini-game keybind while waiting for Bedwars to start.", "Показывает аккуратную плашку с клавишей мини-игры во время ожидания старта Bedwars.");
        put("Auto-Open in Waiting Lobby", "Авто-открытие в лобби ожидания");
        put("Automatically launch the mini-game window when entering a Bedwars waiting lobby.", "Автоматически открывает окно мини-игры при входе в лобби ожидания Bedwars.");
        put("Auto-Close When Game Starts", "Авто-закрытие при старте игры");
        put("Automatically close the mini-game screen the moment Bedwars begins so you never stand AFK.", "Автоматически закрывает мини-игру, когда катка в Bedwars начинается, чтобы не стоять АФК.");
        put("Launch Mini-Game Now", "Запустить мини-игру сейчас");
        put("Open the RTConfig Mini-Game Arcade immediately.", "Открыть окно мини-игр RTConfig прямо сейчас.");
        put("Play Mini-Game", "Играть");
    }

    private RTConfigI18n() {
    }

    private static void put(String en, String ru) {
        EN_TO_RU.put(en, ru);
    }

    public static boolean isRussian() {
        return Preferences.language == 1;
    }

    public static String tr(String text) {
        if (text == null || text.isEmpty() || !isRussian()) {
            return text;
        }
        String direct = EN_TO_RU.get(text);
        if (direct != null) {
            return direct;
        }
        if (text.startsWith("Active: ")) {
            int sep = text.indexOf("  |  Accent ");
            if (sep > 8) {
                String label = text.substring(8, sep);
                String hex = text.substring(sep + 12);
                return "Активна: " + tr(label) + "  |  Акцент " + hex;
            }
            return "Активна: " + tr(text.substring(8));
        }
        return text;
    }

    public static String enToRuOrSame(String text) {
        if (text == null || text.isEmpty()) return "";
        String mapped = EN_TO_RU.get(text);
        return mapped != null ? mapped : text;
    }
}
