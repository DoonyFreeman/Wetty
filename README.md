# Wetty

Локальный дневник цикла для Android. Первая итерация собирается в Android Studio. В ней есть знакомство, необязательные имя и дата начала, счётчик дня, изменение и удаление профиля. Использовать для проверки только вымышленные данные. Внешний вид пока не принят.

1. [Что исправить в первую очередь и как проверить результат](docs/rose-acceptance.md)
2. [Функции, данные и порядок итераций](docs/specification.md)
3. [Восемь выбранных макетов и решения по продукту](docs/discussion.md)
4. [Компоненты Compose и геометрия](docs/superpowers/plans/rose-compose.md) · [План экранов](docs/superpowers/plans/2026-12-18-wetty-rose.md)

Откройте корень проекта в Android Studio с Android SDK 37. Выберите модуль app и эмулятор Android 9 или новее. Для проверки из терминала выполните

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew installDebug
```

Отладочный APK появится в `app/build/outputs/apk/debug/app-debug.apk`. Публикация релиза и подпись отдельным ключом в эту итерацию не входят.
