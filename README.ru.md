<div align="center">

<p>
  <a href="README.md"><img src="https://img.shields.io/badge/EN-English-181b22?style=flat-square" alt="English" /></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/RU-%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-e11d48?style=flat-square" alt="Русский" /></a>
</p>

<h1>RTConfig</h1>

<p><strong>Конфиг, HUD, визуальные утилиты и апскейлер GLSL 1.20 для Minecraft 1.8.9 (Forge)</strong></p>

<p>
  <a href="../../releases"><img src="https://img.shields.io/badge/Release-v0.2.2--alpha249-181b22?style=flat-square" alt="Release v0.2.2-alpha249" /></a>
  <a href="https://files.minecraftforge.net"><img src="https://img.shields.io/badge/Forge-11.15.1-181b22?style=flat-square" alt="Forge 11.15.1" /></a>
  <a href="https://adoptium.net"><img src="https://img.shields.io/badge/Java-8%20%7C%2021-181b22?style=flat-square" alt="Java 8 | 21" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-LGPL--3.0-181b22?style=flat-square" alt="LGPL-3.0" /></a>
</p>

<p>
  <a href="#upscaler">Апскейлер</a> ·
  <a href="#features">Функции</a> ·
  <a href="#themes">Темы</a> ·
  <a href="#storage">Файлы</a> ·
  <a href="#installation">Установка</a> ·
  <a href="#build">Сборка</a>
</p>

<img src=".github/assets/banner.jpg" alt="Эмблема RTConfig RTC" width="100%" />

<br /><br />

<img src=".github/assets/specs_ru.svg" alt="Характеристики RTConfig" width="100%" />

</div>

<hr />

<h2 id="upscaler">Темпоральный апскейлер и FG ×2</h2>

<p>Находится в разделе <strong>Optimizer → Upscaler</strong>. Работает в обычной игре без шейдеров на строгом <strong>GLSL 1.20</strong> — на ПК OpenGL и в Android MojoLauncher / GL4ES.</p>

<div align="center">
  <img src=".github/assets/upscaler_preview.jpg" alt="Иллюстрация: более мягкий кадр в пониженном разрешении слева и чёткий после апскейла справа" width="100%" />
  <p><sub>Иллюстрация разницы между более мягким входом (слева) и резким выходом (справа).</sub></p>
</div>

| Пресет | Масштаб | Описание |
| :--- | :---: | :--- |
| **Native AA** | `100%` | Темпоральное сглаживание, FXAA и резкость в нативном разрешении |
| **Ultra Quality** | `80%` | Минимальная потеря чёткости и заметная разгрузка видеокарты |
| **Quality** *(по умолч.)* | `67%` | Баланс резкости и производительности |
| **Balanced** | `58%` | Хороший прирост FPS на 1080p+ и мобильных GPU |
| **Performance** | `50%` | Максимальная экономия заполнения экрана |
| **Custom** | `40%–100%` | Ручная настройка масштаба рендера |

- **Конвейер изображения**: накопление кадров с компенсацией камеры и защитой от шлейфов `Ghost Guard` (3×3), лёгкий `FXAA` и адаптивная резкость `CAS/RCAS`.
- **Апскейлить HUD** *(включено по умолчанию)*: игровой HUD и NanoVG-виджеты рисуются в том же пониженном разрешении (со stencil-буфером) с сохранением нативного `ScaledResolution`, после чего проходит один общий проход `FXAA + CAS` по миру и HUD. Открытые меню всегда остаются в 100% нативе.
- **Генерация кадров ×2 (`FG ×2`)**: чередует реальные кадры мира с промежуточными и пропускает синтез при резких поворотах, телепортах и открытых меню (`Motion Reset`). HUD при этом не двоится и не дёргается.
- **Управление и совместимость**: быстрое переключение в игре на <strong>Alt + U</strong>. В `Profiler HUD` выводятся активный масштаб и честные счётчики `Real → Out FPS`. При включённых шейдерах OptiFine апскейлер автоматически отключается.

<hr />

<h2 id="features">Что внутри</h2>

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>HUD и геймплей</h3>
      <ul>
        <li><strong>Счётчики:</strong> FPS, CPS, Ping, координаты (включая Ад), скорость, таймер сессии</li>
        <li><strong>Бой и экипировка:</strong> Keystrokes (WASD, LMB/RMB, Space), броня и эффекты зелий</li>
        <li><strong>Удобства:</strong> Toggle Sprint/Sneak, ресурсы BedWars, FastBuy, Hit Delay Fix, MouseTweaks</li>
        <li><strong>Сеть и чат:</strong> Auto-GG, ChatMacros, кнопка Reconnect в меню паузы и Auto-Reconnect</li>
        <li><strong>Редактор HUD:</strong> перетаскивание NanoVG-виджетов, сетка привязки и стили карточек</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Меню, утилиты и визуал</h3>
      <ul>
        <li><strong>Спокойный интерфейс:</strong> NanoVG для HUD, Elementa для меню, матовые панели без лишнего свечения</li>
        <li><strong>Сеть и версии:</strong> встроенный <strong>Proxy Manager</strong> и <strong>Version Manager</strong> (вплоть до 26.3)</li>
        <li><strong>Главное меню:</strong> редактор макета, панорама 360°, обои (фото/GIF), эмблема <code>RTC</code> под цвет темы</li>
        <li><strong>Редакторы:</strong> редактор прицела (до 16 кадров), скины и плащи, кастомный курсор</li>
        <li><strong>Интерфейс:</strong> обновлённый инвентарь, чат (1000 строк, время, копирование), Tab и скорборд</li>
        <li><strong>Визуал и FPS:</strong> Smooth Zoom, FreeLook 360°, Motion Blur, Profiler HUD, отсечение и очистка RAM</li>
      </ul>
    </td>
  </tr>
</table>

<p>Навигация: вкладка <strong>Все</strong>, переключение <code>1–4</code> и <code>Ctrl+Tab</code>, поиск по <code>/</code> со сбросом (<code>×</code>), отдельные <code>.json</code>-профили (дубликат, папка, удаление в 2 клика), полная локализация <strong>RU / EN</strong>.</p>

<hr />

<h2 id="themes">Темы</h2>

<div align="center">
  <img src=".github/assets/themes.svg" alt="Все 13 встроенных тем RTConfig" width="100%" />
</div>

<p>Для каждой темы настраиваются акцент, размытие и общий шрифт (Vanilla, Serif, Sharp, Simple) с полной поддержкой кириллицы.</p>

<hr />

<h2 id="storage">Файлы и миграция</h2>

<p>Конфиги, профили, обои, скины и ресурсы хранятся в <code>.minecraft/RTConfig/</code>. Если при первом запуске найдена старая папка <code>OneConfig/</code>, данные автоматически переносятся в <code>RTConfig/</code> без удаления оригинала.</p>

<hr />

<h2 id="installation">Установка и сборка</h2>

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Установка</h3>
      <ol>
        <li>Скачай <code>RTConfig-1.8.9-forge-0.2.2-alpha249-full.jar</code> из <a href="../../releases"><strong>Releases</strong></a>.</li>
        <li>Помести JAR в папку <code>.minecraft/mods</code>.</li>
        <li>Запусти <strong>Minecraft 1.8.9 (Forge 11.15.1)</strong>.</li>
        <li>Нажми <strong>Right Shift</strong> или введи <code>/rtconfig</code> в чат.</li>
      </ol>
    </td>
    <td width="50%" valign="top">
      <h3 id="build">Сборка из исходников</h3>
      <p>Понадобятся <strong>JDK 21</strong> (Gradle), <strong>JDK 8</strong> (под 1.8.9) и <strong>Git</strong>.</p>
<pre><code>git clone https://github.com/RAKONAGIBATOR69/RTConfig.git
cd RTConfig/RTConfig
./gradlew build189 --no-daemon</code></pre>
      <p><sub>Готовый файл: <code>build/libs/RTConfig-1.8.9-forge-0.2.2-alpha249-full.jar</code></sub></p>
    </td>
  </tr>
</table>

<br />

<div align="center">
  <a href="LICENSE">
    <img src=".github/assets/footer.svg" alt="RTConfig · LGPL-3.0" width="100%" />
  </a>
</div>
