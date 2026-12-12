# Lumenar

Визуальный клиент (Fabric, Minecraft 1.21.11) в палитре северного сияния.

- HUD: watermark, FPS, Ping, XYZ, CPS, Keystrokes
- Анимированный aurora-градиент
- Меню на Right Shift (настраивается в Controls), конфиг: `config/lumenar.json`

## Сборка
1. JDK 21
2. `gradle wrapper --gradle-version 9.2.1` (один раз, если нет gradlew)
3. `./gradlew build` -> `build/libs/lumenar-1.0.0.jar`
4. Положить jar + Fabric API в `mods/`

Тест из IDE: `./gradlew runClient`
