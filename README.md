# Лабораторна робота №5 — Java 25 / Kotlin interop

Варіант **V=2**: номер залікової книжки **4103**, `4103 mod 3 = 2`. Тема — оптимізатор динамічного каталогу товарів. Один Gradle-модуль складається з Java-репозиторію й незмінних `record`-моделей у `ua.kpi.comsys.polyglot.java`, Kotlin-сервісу в `ua.kpi.comsys.polyglot.kotlin` та Java-клієнта `ua.kpi.comsys.java.HybridApp` (цей пакет окремо вказаний для головного класу в умові).

`JavaProductRepository.findBasePrice` імітує блокуючий запит (150–250 мс) та повертає ціну товару з ID 101–104 або `null` для невідомого. Пакет позначено `@NullMarked`, а потенційно відсутню ціну — `@Nullable` (JSpecify). Kotlin компілюється з `-Xjspecify-annotations=strict`: виклик репозиторію має тип `BigDecimal?`, тому fallback `?: defaultPrice` необхідний для компіляції. `ProductBatchQuery` створює захисну копію списку; `PricingSummary` зберігає результат.

`ProductCatalogOptimizer.calculateBatchValue` виконує окремий `async(loomDispatcher)` на кожен ID усередині `coroutineScope`, збирає результати `awaitAll` та підсумовує ціни (дублікати рахуються повторно). Диспетчер побудовано на `Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`. Клас реалізує `AutoCloseable`; після завершення майбутніх запитів закривайте його через `try-with-resources` / `use`. Від’ємний defaultPrice не допускається. Порожня партія дає нульову вартість.

Асинхронний Java-friendly фасад `calculateBatchValueAsync` повертає `CompletableFuture<PricingSummary>`. З Java його можна викликати на екземплярі без `.Companion` із одним параметром завдяки `@JvmOverloads`; також є статичний `@JvmStatic`-метод, що приймає репозиторій. `@Throws` декларує помилку параметрів у Java-сигнатурі; помилки *після* створення future передаються через її exceptional completion. Оскільки фасад не має параметра категорії, для нього використовується `"ALL"`; suspend-метод приймає категорію з `ProductBatchQuery`. Kotlin extension `storeHeader()` доступна з Java як `ProductRepositoryExtensionsKt.storeHeader(repository)`.

## Запуск

Потрібна **JDK 25**. На цій машині системна Java може бути старішою, тому для fish (або bash) можна передати шлях до JDK 25 одній команді:

```bash
env JAVA_HOME=/nix/store/59hn3lxp64cgh3498l98bja99jcgn1q6-openjdk-25.0.5.0.3+1/lib/openjdk ./gradlew test
env JAVA_HOME=/nix/store/59hn3lxp64cgh3498l98bja99jcgn1q6-openjdk-25.0.5.0.3+1/lib/openjdk ./gradlew build
env JAVA_HOME=/nix/store/59hn3lxp64cgh3498l98bja99jcgn1q6-openjdk-25.0.5.0.3+1/lib/openjdk ./gradlew run
```

На іншій машині замініть шлях на власний JDK 25 або встановіть `JAVA_HOME` перед запуском. Тести охоплюють Java↔Kotlin ABI, extension, асинхронні перегрузки, fallback для null, валідацію, незмінність record і паралельність. Перший запуск Gradle може завантажувати Kotlin/JSpecify/Coroutines, але тест не містить тривалого навантажувального бенчмарка.

## Перевірка байткоду

Після `build` командою `javap` з JDK 25 перевірте Kotlin та Java класи:

```bash
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/ProductCatalogOptimizer.class | grep 'major version'
javap -v build/classes/java/main/ua/kpi/comsys/java/HybridApp.class | grep 'major version'
```

Обидва повинні показати `major version: 69`. `javap -p build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/ProductCatalogOptimizer.class` показує згенеровані Java-доступні перегрузки й статичний метод.

Звіт: [lab5.typ](lab5.typ), готовий PDF: [lab5.pdf](lab5.pdf). Збірка PDF — `typst compile lab5.typ lab5.pdf`. Код необхідно опублікувати в публічному GitHub-репозиторії, посилання на нього прикріпити в Classroom.
