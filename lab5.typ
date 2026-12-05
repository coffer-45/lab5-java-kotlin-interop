#set page(paper: "a4", margin: (left: 2.2cm, right: 1.8cm, top: 1.8cm, bottom: 1.8cm), numbering: none)
#set text(font: "New Computer Modern", lang: "uk", size: 11.5pt)
#set par(justify: true, leading: 0.65em, first-line-indent: 1.25cm)
#set heading(numbering: "1.1")
#show heading.where(level: 1): it => block(above: 1em, below: 0.5em)[
  #set text(size: 14pt, weight: "bold")
  #it
]
#let noindent(body) = par(first-line-indent: 0pt, body)

#set par(first-line-indent: 0pt, justify: false)
#align(center)[
  #image("letterhead.png", width: 68%)
  #v(0.35cm)
  #text(size: 14pt)[Національний технічний університет України] \
  #text(size: 14pt)[«Київський політехнічний інститут імені Ігоря Сікорського»]
  #v(0.4cm)
  #text(size: 13pt)[Факультет інформатики та обчислювальної техніки] \
  #text(size: 13pt)[Кафедра обчислювальної техніки]
]
#v(1fr)
#align(center)[
  #text(size: 20pt, weight: "bold")[Технології розробки на платформі Java]
  #v(0.45cm)
  #text(size: 18pt, weight: "bold")[Лабораторна робота №5]
  #v(0.18cm)
  #text(size: 13pt)[«Двосторонній бінарний та синтаксичний інтероп Java 25 і Kotlin»]
]
#v(1fr)
#align(right)[
  #block(width: 8.5cm)[
    #align(left)[
      Виконав: студент 3 курсу ФІОТ, \
      групи ІО-41 \
      #emph[Вовк Андрій Андрійович] \
      Залікова книжка № 4103
    ]
  ]
]
#v(1fr)
#align(center)[Київ --- 2026]

#pagebreak()
#set page(numbering: "1", number-align: center + bottom)
#counter(page).update(1)
#set par(first-line-indent: 1.25cm, justify: true)

= Тема, мета та варіант

#noindent[*Тема:* двосторонній інтероп між Java 25 та Kotlin: типи record, null-safety, корутини на віртуальних потоках та Java-friendly ABI.]

#noindent[*Мета:* побудувати мультимовний модуль із Java-репозиторієм і Kotlin-сервісом, що паралельно читає дані, та перевірити використання сервісу зі звичайного Java-клієнта.]

#noindent[*Визначення варіанта:* номер залікової книжки $N = 4103$.]
#align(center)[$ V = N mod 3 = 4103 mod 3 = 2. $]

Для варіанта $V=2$ створено оптимізатор каталогу товарів. Пакети Java-репозиторію, Kotlin-сервісу й Java-клієнта відповідають конкретним пакетним шляхам зі специфікації: #raw("ua.kpi.comsys.polyglot.java"), #raw("ua.kpi.comsys.polyglot.kotlin") та #raw("ua.kpi.comsys.java").

= Моделі, контракт null-safety та репозиторій

Клас #raw("ProductBatchQuery") реалізовано як Java #raw("record") із компактним конструктором: #raw("productIds") і #raw("categoryFilter") не можуть бути #raw("null"), а #raw("List.copyOf") гарантує незмінність списку та забороняє його нульові елементи. #raw("PricingSummary") зберігає число товарів, сумарну вартість і список категорій. Пакет Java позначено #raw("@NullMarked") у #raw("package-info.java").

#raw("JavaProductRepository") зберігає тестові ціни для ID 101–104; #raw("findBasePrice") імітує блокуюче I/O через #raw("Thread.sleep") із затримкою 150–250 мс, після чого повертає #raw("BigDecimal") або #raw("null") для невідомого ID. Повернення явно позначено #raw("@Nullable"). Налаштування #raw("-Xjspecify-annotations=strict") примушує Kotlin трактувати цей результат як #raw("BigDecimal?"); без оператора #raw("?:") його не можна безпечно використовувати як ненульовий #raw("BigDecimal").

= Корутини та ABI для Java

Метод #raw("calculateBatchValue") у Kotlin запускає корутину #raw("async(loomDispatcher)") на кожен ID у межах #raw("coroutineScope"), збирає ціни через #raw("awaitAll"), підставляє #raw("defaultPrice") замість #raw("null") та обчислює суму. #raw("loomDispatcher") побудовано через #raw("Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()"). Сервіс реалізує #raw("AutoCloseable") і при закритті завершує scope та диспетчер.

#figure(
  table(
    columns: (4.3cm, 9.8cm), align: (left, left), inset: 5pt, stroke: 0.55pt,
    table.header([*Рівень*], [*Контракт / роль*]),
    [Java record], [#raw("ProductBatchQuery"), #raw("PricingSummary"): незмінні дані й валідація.],
    [Java repository], [#raw("findBasePrice(long)"): ціна або #raw("@Nullable null"); #raw("getStoreLocation()"): назва складу.],
    [Kotlin service], [#raw("coroutineScope"), #raw("async"), #raw("awaitAll"), fallback на відсутню ціну.],
    [Java ABI], [#raw("CompletableFuture"), #raw("@JvmOverloads"), #raw("@JvmStatic") і #raw("@Throws").],
  ),
  caption: [Шари мультимовного модуля],
)

Фасад #raw("calculateBatchValueAsync") повертає #raw("CompletableFuture<PricingSummary>"). #raw("@JvmOverloads") дозволяє Java-клієнту не передавати #raw("defaultPrice"), який дорівнює 10; #raw("@JvmStatic") додає варіант статичного виклику без #raw(".Companion"). Фасад не приймає категорію, тому формує запит із категорією #raw("ALL"); suspend-метод приймає довільну категорію через #raw("ProductBatchQuery"). #raw("@Throws") декларує синхронну помилку аргументів; помилки під час виконання корутин передаються як exceptional completion #raw("CompletableFuture"). Розширення #raw("storeHeader") з Java доступне через статичний метод #raw("ProductRepositoryExtensionsKt.storeHeader(repository)").

= Перевірка роботи

Мультимовний проєкт збирається через Gradle 9.2.1 і Kotlin 2.3.0, JSpecify та Kotlin Coroutines задані в #raw("gradle/libs.versions.toml"). На JDK 25 команди #raw("./gradlew test") і #raw("./gradlew run") завершилися успішно. Java-клієнт вивів заголовок #raw("<< STORE: KPI-COMSYS-MAIN >>") і підсумок для [101, 102, 999]: три товари, сума 189.49, категорія #raw("ALL"). Перші два ID мали ціни 49.99 та 129.50, для невідомого ID застосовано значення за замовчуванням 10.

JUnit-тести перевіряють виклики Java↔Kotlin (включно зі статичним фасадом і extension), нульові значення, валідацію record, захисне копіювання, дублікати ID, порожню партію та одночасний запуск чотирьох звернень. Для перевірки байткоду виконано #raw("javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/ProductCatalogOptimizer.class"): результат — #raw("major version: 69"), тобто Java 25. #raw("javap -p") підтвердив генерацію перегрузок і статичного методу.

= Висновок

Реалізовано повний цикл обміну Java record-даними між Java та Kotlin. Контракт JSpecify перевіряється компілятором Kotlin, а корутини на віртуальних потоках одночасно виконують блокуючі запити репозиторію. Java-клієнт викликає extension і Kotlin-фасад ідіоматично, не звертаючись до #raw(".Companion"); обидві мови компілюються у байткод версії 69.
