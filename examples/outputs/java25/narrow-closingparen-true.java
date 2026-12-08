package com.example.showcase;

// Scenario 67: Import-section commentary anchors (stable diff markers before import list)
/* Block comment variant for scenario67 so both line and block commentary near imports are formatted. */
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.StructuredTaskScope;
import java.util.function.Function;
import java.util.function.Predicate;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;

// Scenario 1: Class declaration with long implements list
public class FormatterShowcase
        implements
                Comparable<FormatterShowcase>,
                java.io.Serializable,
                Cloneable,
                AutoCloseable
{
    // Scenario 2: Field declarations with annotations
    private static final long serialVersionUID = 1L;
    @Deprecated
    private String legacyField;
    private final List<String> items;
    private final Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField;
    private final ExecutorService executorService;
    // Scenario 2b: Long field lambda initializer
    private static final java.util.function.Predicate<String> LONG_FIELD_LAMBDA_FILTER =
            value -> value != null
                    && value
                        .trim()
                        .length() > 3
                    && value.startsWith("prefix");

    // Scenario 3: Constructor with many parameters
    public FormatterShowcase(
            String legacyField,
            List<String> items,
            Map<String, List<Optional<CompletableFuture<String>>>> complexGenericField,
            boolean validateOnConstruction,
            String defaultLocale,
            ExecutorService executorService
    ) {
        this.legacyField = legacyField;
        this.items = items;
        this.complexGenericField = complexGenericField;
        this.executorService = executorService;
        if (validateOnConstruction) {
            validate(defaultLocale);
        }
    }

    // Scenario 4: Method with long parameter list and generics
    public static <T extends Comparable<T>> List<T> filterAndSort(
            List<T> input,
            Predicate<T> predicate,
            java.util.Comparator<T> comparator,
            boolean removeDuplicates,
            int maxResults
    ) {
        var stream = input
            .stream()
            .filter(predicate)
            .sorted(comparator);
        if (removeDuplicates) {
            stream = stream.distinct();
        }
        return stream
            .limit(maxResults)
            .collect(Collectors.toList());
    }

    // Scenario 5: Method chaining with streams
    public List<String> getProcessedItems() {
        return items
            .stream()
            .filter(item -> item != null
                    && !item.isBlank())
            .map(String::trim)
            .map(String::toLowerCase)
            .filter(item -> item.length() > 3)
            .sorted()
            .distinct()
            .collect(Collectors.toList());
    }

    // Scenario 6: Method chaining with builder pattern
    public String buildQuery() {
        return new StringBuilder()
            .append("SELECT ")
            .append(String.join(
                    ", ",
                    getColumns()
            ))
            .append(" FROM ")
            .append(getTableName())
            .append(" WHERE ")
            .append(buildWhereClause())
            .append(" ORDER BY ")
            .append(getOrderColumn())
            .append(" LIMIT ")
            .append(getLimit())
            .toString();
    }

    // Scenario 7: Lambda expressions
    private final java.util.function.Function<String, String> annotatedFieldLambda =
            (@org.jspecify.annotations.Nullable var value) -> value;

    public void processWithCallbacks() {
        items.forEach(item -> System.out.println(item));

        items
            .stream()
            .filter(item -> {
                var trimmed = item.trim();
                return !trimmed.isEmpty()
                        && trimmed.length() > 3;
            })
            .forEach(item -> System.out.println(item));

        CompletableFuture
            .supplyAsync(
                    () -> {
                        loadData();
                        return processData();
                    },
                    executorService
            )
            .thenApply(result -> transformResult(
                    result,
                    getDefaultOptions()
            ))
            .thenAccept(finalResult -> {
                saveResult(finalResult);
                notifyListeners(finalResult);
            })
            .exceptionally(ex -> {
                logError(
                        "Processing failed",
                        ex
                );
                return null;
            });
    }

    // Scenario 8: Ternary expressions
    public String getDisplayName() {
        var shortTernary = items.isEmpty(/* collection */) ? "none" : "some";
        var longTernary = legacyField != null
                && !legacyField.isBlank()
                ? /* preferred */ legacyField
                    .trim()
                    .toUpperCase()
                : /* fallback */ items
                    .stream()
                    .findFirst()
                    .orElse("unknown")
                    .toUpperCase();
        return longTernary;
    }

    // Scenario 9: Binary operator wrapping and trailing comments
    public boolean isValid() {
        return legacyField != null
                && !legacyField.isBlank()
                && items != null
                && !items.isEmpty()
                && items
                    .stream()
                    .allMatch(item -> item != null
                            && !item.isBlank())
                && complexGenericField != null
                && complexGenericField.size() > 0;
    }

    public void updateTagIndex(
            int[] tagIdxMultipliers,
            int[][] tagValues,
            int i
    ) {
        // +1 to account for "no value" (omitted tag)
        tagIdxMultipliers[i] = tagIdxMultipliers[i - 1] * (tagValues[i - 1].length + 1);
    }

    // Scenario 9b: Boolean operator chain with nested wrapped method chain operand
    public boolean hasMatchingItem(String query) {
        return items != null
                && items
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .map(String::toLowerCase)
                    .anyMatch(s -> s.contains(query.toLowerCase()));
    }

    // Scenario 10: If/else without braces
    public String categorize(int value) {
        if (value < 0) {
            return "negative";
        } else if (value == 0) {
            return "zero";
        } else if (value < 10) {
            return "small";
        } else if (value < 100) {
            return "medium";
        } else {
            return "large";
        }
    }

    // Scenario 11: Nested generics and long method calls
    public Map<String, List<String>> groupByFirstLetter() {
        return items
            .stream()
            .filter(item -> item != null
                    && !item.isBlank())
            .collect(Collectors.groupingBy(
                    item -> String
                        .valueOf(item.charAt(0))
                        .toUpperCase(),
                    Collectors.mapping(
                            String::toLowerCase,
                            Collectors.toList()
                    )
            ));
    }

    // Scenario 12: Try-with-resources
    public void copyFile(
            Path source,
            Path destination
    ) throws IOException {
        try (var input = new FileInputStream(source.toFile());
                var output = new FileOutputStream(destination.toFile());
                var buffered = new BufferedInputStream(input)
        ) {
            buffered.transferTo(output);
        }
    }

    // Scenario 13: Annotation placement (including JSpecify type-use)
    @Deprecated
    @SuppressWarnings({
            "unchecked",
            "rawtypes"
    })
    public @org.jspecify.annotations.Nullable String findItem(String query) {
        return items
            .stream()
            .filter(item -> item.contains(query))
            .findFirst()
            .orElse(null);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int compareTo(FormatterShowcase other) {
        return this.legacyField.compareTo(other.legacyField);
    }

    public static @Deprecated String annotationBetweenModifiers() {
        return "legacy";
    }

    public @Deprecated String annotationOnFollowingLine() {
        return legacyField;
    }

    // Scenario 14: Array initializers
    public static final String[] DEFAULT_COLUMNS = {
            "id",
            "name",
            "email",
            "created_at",
            "updated_at",
            "status",
            "role",
            "department",
            "very_long_column_name_created_timestamp_millis",
            "very_long_column_name_updated_timestamp_millis",
            "very_long_column_name_external_system_identifier"
    };
    public static final int[] SMALL_ARRAY = {
            1,
            2,
            3
    };

    // Scenario 15: Enum declarations
    enum Priority {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    enum HttpStatus {
        OK(
                200,
                "OK"
        ),
        CREATED(
                201,
                "Created"
        ),
        BAD_REQUEST(
                400,
                "Bad Request"
        ),
        UNAUTHORIZED(
                401,
                "Unauthorized"
        ),
        FORBIDDEN(
                403,
                "Forbidden"
        ),
        NOT_FOUND(
                404,
                "Not Found"
        ),
        INTERNAL_SERVER_ERROR(
                500,
                "Internal Server Error"
        );
        private final int code;
        private final String message;

        HttpStatus(
                int code,
                String message
        ) {
            this.code = code;
            this.message = message;
        }

        public int getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }
    }

    // Scenario 16: Long string concatenation
    public String buildMessage() {
        var traditional = "Hello "
                + legacyField
                + ", you have "
                + items.size()
                + " items in your collection. "
                + "Please review them at your earliest convenience. "
                + "If you have any questions, please contact support.";
        return traditional;
    }

    // Scenario 17: Nested interface
    @FunctionalInterface
    interface Transformer<T, R> {
        R transform(T input);
    }

    // Scenario 18: Complex generic method signature
    public <T extends Comparable<T> & java.io.Serializable, R extends List<? super T>> R transformAndCollect(
            List<T> source,
            Function<T, R> transformer,
            java.util.function.BinaryOperator<R> combiner
    ) {
        return source
            .stream()
            .map(transformer)
            .reduce(combiner)
            .orElseThrow(() -> new IllegalStateException("Cannot transform empty list"));
    }

    // Scenario 19: Multiple single-line methods
    @Override
    public void close() {
        /* cleanup */
    }

    @Override
    public String toString() {
        return "FormatterShowcase{" + "legacyField='" + legacyField + "'" + ", items=" + items + "}";
    }

    // Scenario 20: Default and static interface methods
    interface Validator<T> {
        boolean validate(T item);

        default Validator<T> and(Validator<T> other) {
            return item -> this.validate(item)
                    && other.validate(item);
        }

        default Validator<T> or(Validator<T> other) {
            return item -> this.validate(item)
                    || other.validate(item);
        }

        static <T> Validator<T> alwaysTrue() {
            return item -> true;
        }
    }

    // Scenario 21: Record declarations
    record UserProfile(
            String name,
            String email,
            int age
    ) {}

    record DetailedProfile(
            String firstName,
            String lastName,
            String email,
            String phone,
            String address,
            String city,
            String country,
            int age
    ) {
        DetailedProfile {
            if (age < 0) {
                throw new IllegalArgumentException("Age must be non-negative: " + age);
            }
        }
    }

    // Scenario 22: Sealed interface hierarchy
    sealed interface Shape permits Shape.Circle, Shape.Rectangle, Shape.Triangle {
        double area();

        record Circle(double radius) implements Shape {
            @Override
            public double area() {
                return Math.PI * radius * radius;
            }
        }

        record Rectangle(
                double width,
                double height
        ) implements Shape {
            @Override
            public double area() {
                return width * height;
            }
        }

        record Triangle(
                double base,
                double height
        ) implements Shape {
            @Override
            public double area() {
                return 0.5 * base * height;
            }
        }
    }

    // Scenario 23: Pattern matching instanceof
    public String describeShape(Shape shape) {
        if (shape instanceof Shape.Circle circle) {
            return "Circle with radius " + circle.radius() + " and area " + String.format(
                    "%.2f",
                    circle.area()
            );
        } else if (shape instanceof Shape.Rectangle rect
                && rect.width() == rect.height()) {
            return "Square with side " + rect.width();
        } else if (shape instanceof Shape.Rectangle rect) {
            return "Rectangle " + rect.width() + " by " + rect.height();
        } else if (shape instanceof Shape.Triangle tri) {
            return "Triangle with base " + tri.base() + " and height " + tri.height();
        } else {
            return "Unknown shape";
        }
    }

    // Scenario 24: Switch expressions
    public double getScaleFactor(Shape shape) {
        return switch (shape) {
            case Shape.Circle c -> c.radius() > 100 ? 0.5 : 1.0;
            case Shape.Rectangle r -> r.width() == r.height() ? 1.0 : 0.75;
            case Shape.Triangle t -> 1.0;
        };
    }

    // Scenario 25: Text blocks
    public String generateReport() {
        return """
                Report for %s
                =============
                Items: %d
                Status: %s
                """
            .formatted(
                    legacyField,
                    items.size(),
                    isValid() ? "valid" : "invalid"
            );
    }

    // Scenario 26: Record patterns in switch
    public String serializeShape(Shape shape) {
        return switch (shape) {
            case Shape.Circle(var r) -> "circle:" + r;
            case Shape.Rectangle(var w, var h) -> "rect:" + w + "x" + h;
            case Shape.Triangle(var b, var h) -> "tri:" + b + "x" + h;
        };
    }

    // Scenario 27: Switch with guards (when clauses)
    public String classifyShape(Shape shape) {
        return switch (shape) {
            case Shape.Circle(var r) when r > 100 -> "large circle";
            case Shape.Circle(var r) when r > 10 -> "medium circle";
            case Shape.Circle c -> "small circle";
            case Shape.Rectangle(var w, var h) when w == h -> "square with side " + w;
            case Shape.Rectangle(var w, var h) when w > h * 2 -> "wide rectangle " + w + " by " + h;
            case Shape.Rectangle r -> "rectangle " + r.width() + " by " + r.height();
            case Shape.Triangle(var b, var h) when b * h / 2 > 1000 -> "large triangle";
            case Shape.Triangle t -> "triangle with base " + t.base();
        };
    }

    // Scenario 28: Virtual threads
    public void processWithVirtualThreads(List<String> urls) throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = urls
                .stream()
                .map(url -> executor.submit(() -> fetchAndProcess(url)))
                .toList();
            for (var future : futures) {
                var result = future.get();
                System.out.println("Processed: " + result);
            }
        }
    }

    // Scenario 29: Structured concurrency
    record LoadedProfile(
            String name,
            List<String> orders,
            double balance
    ) {}

    public LoadedProfile loadUserProfile(String userId) throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var nameTask = scope.fork(() -> fetchUserName(userId));
            var ordersTask = scope.fork(() -> fetchUserOrders(userId));
            var balanceTask = scope.fork(() -> fetchUserBalance(userId));
            scope
                .join()
                .throwIfFailed();
            return new LoadedProfile(
                    nameTask.get(),
                    ordersTask.get(),
                    balanceTask.get()
            );
        }
    }

    // Scenario 30: Sequenced collections
    public void demonstrateSequencedCollections() {
        var list = List.of(
                "first",
                "second",
                "third",
                "fourth",
                "fifth"
        );
        var first = list.getFirst();
        var last = list.getLast();
        var reversed = list.reversed();
        System.out.println("First: " + first + ", Last: " + last);
        reversed.forEach(System.out::println);
    }

    // Scenario 31: Long for-loop header
    public int sumWithLongForHeader() {
        int sum = 0;
        for (
                int i = 0, j = 0;
                i < items.size()
                        && j < items.size()
                        && legacyField != null
                        && legacyField.length() > 0;
                i++, j++) {
            sum += i + j;
        }
        return sum;
    }

    // Scenario 32: For-each with long element type
    public void forEachLongElementType() {
        for (java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> e :
                complexGenericField.entrySet()) {
            if (e.getKey() != null) {
                sumWithLongForHeader();
            }
        }
    }

    // Scenario 33: While with long condition
    public int drainWhileLong(int start) {
        int i = start;
        while (i < items.size()
                && legacyField != null
                && !legacyField.isEmpty()
                && items
                    .stream()
                    .skip(i)
                    .findFirst()
                    .isPresent()
                && complexGenericField != null) {
            i++;
        }
        return i;
    }

    // Scenario 34: Standalone block lambda
    public void standaloneLambda() {
        java.lang.Runnable r = () -> {
            loadData();
            saveResult(processData());
        };
        r.run();
    }

    // Scenario 35: Lambda as last argument (non-chain call)
    public void sortWithComparator() {
        java.util.Collections.sort(items, (
                                                  String a,
                                                  String b
                                          ) -> {
            return a.compareToIgnoreCase(b);
        });
    }

    // Scenario 35b: Wrapped multi-arg call with trailing block lambda - TDR-021 (header inline, body wraps)
    public String executeWithFallback() {
        return retryRegistry.executeWithFallbackAndCircuitBreakerOnTimeout(longOperationContextDescriptor, () -> {
            loadData();
            return processData();
        });
    }

    // Scenario 36: Constructor chaining with long argument list
    public FormatterShowcase(
            String legacyFieldOnly,
            List<String> itemsOnly,
            boolean validate
    ) {
        this(
                legacyFieldOnly,
                itemsOnly,
                java.util.Collections.emptyMap(),
                validate,
                "en-US",
                java.util.concurrent.ForkJoinPool.commonPool()
        );
    }

    // Scenario 37: Multi-catch
    public void multiCatch() {
        try {
            copyFile(
                    java.nio.file.Paths.get("a"),
                    java.nio.file.Paths.get("b")
            );
        } catch (
                java.io.IOException
                        | java.lang.IllegalStateException
                        | java.lang.IllegalArgumentException
                        | java.lang.UnsupportedOperationException e) {
            logError(
                    "multi-catch",
                    e
            );
        }
    }

    // Scenario 38: Nested ternary
    public String nestedTernary(
            int a,
            int b,
            int c
    ) {
        return a > 0 ? (b > 0 ? (c > 0 ? "all-positive" : "ab-only") : "a-only") : "non-positive-a";
    }

    // Scenario 39: Long assert message
    public void longAssert() {
        assert legacyField != null
                && items != null
                && !items.isEmpty() : 
                "legacyField and items must be populated before calling longAssert in production systems "
                + "with strict validation rules enabled";
    }

    // Scenario 39b: Long string literal in method argument
    public void longExceptionMessage() {
        throw new IllegalStateException(("Component scan for configuration class [%s] could not be used with "
                + "conditions in REGISTER_BEAN phase: %s")
                    .formatted(
                            legacyField,
                            items
                    )
        );
    }

    // Scenario 39c: Text block with formatted arguments
    public void textBlockFormattedMessage(
            String a,
            String b,
            String c
    ) {
        throw new IllegalStateException("""
                Package-private method [%s] declared in class [%s] cannot be advised by CGLIB-proxied handler class [%s], because it is effectively private.
                """
            .formatted(
                    a,
                    b,
                    c
            )
        );
    }

    // Scenario 39d: Long JSON literal with escaped quotes
    public String longEscapedJsonLiteral() {
        return "{\"string\":\"bar\",\"int\":3,\"long\":3456789123,\"float\":3.142,\"double\":3."
                + "141592653589793,\"true\":true,\"false\":false,\"null\":null}";
    }

    // Scenario 40: Synchronized block
    public void synchronizedBlock() {
        synchronized (complexGenericField != null ? complexGenericField : java.util.Collections.emptyMap()) {
            loadData();
        }
    }

    // Scenario 41: Anonymous class
    public java.util.Comparator<String> anonymousComparator() {
        return new java.util.Comparator<String>() {
            @Override
            public int compare(
                    String o1,
                    String o2
            ) {
                return o1.length() - o2.length();
            }
        };
    }

    // Scenario 42: Do-while with long condition
    public int doWhileLong(int n) {
        int i = n;
        do {
            i--;
        } while (i >= 0
                && legacyField != null
                && items != null
                && !items.isEmpty()
                && items.size() > i
                && complexGenericField != null);
        return i;
    }

    // Scenario 43: Long return expression
    public String longReturnExpression() {
        return items
            .stream()
            .filter(item -> item != null
                    && !item.isEmpty())
            .map(String::trim)
            .sorted()
            .findFirst()
            .orElse("none")
            .toUpperCase()
            .concat("-")
            .concat(legacyField != null ? legacyField : "x");
    }

    // Scenario 44: Lambda with long parameter list (line length)
    public void longLambdaParameters() {
        java.util.function.BiFunction<
                java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>>,
                Integer> cmp =
                (
                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> left,
                        java.util.Map.Entry<String, java.util.List<Optional<CompletableFuture<String>>>> right
                ) -> left
                    .getKey()
                    .compareTo(right.getKey());
        cmp.apply(
                null,
                null
        );
    }

    // Scenario 45: Switch entry with long guard (line length)
    public String switchLongGuard(Object o) {
        return switch (o) {
            case String s
                    when s.length() > 0
                            && legacyField != null
                            && !legacyField.isBlank()
                            && items != null
                            && !items.isEmpty()
                            && s.contains(legacyField)
                            && s
                                .trim()
                                .toLowerCase()
                                .startsWith("prefix") -> "string-match";
            default -> "other";
        };
    }

    // Scenario 46: Flexible constructor bodies (Java 25 / JEP 513) — statements before explicit super(...)
    static class FlexibleConstructorParentScenario46 {
        protected final String id;

        FlexibleConstructorParentScenario46(String id) {
            this.id = id;
        }
    }

    public static final class FlexibleConstructorChildScenario46 extends FlexibleConstructorParentScenario46 {
        private final int checksum;

        public FlexibleConstructorChildScenario46(
                String id,
                int checksum
        ) {
            if (id == null) {
                throw new IllegalArgumentException("id");
            }
            super(id.trim());
            this.checksum = checksum;
        }

        public String describe() {
            return id + ":" + checksum;
        }
    }

    // Scenario 47: Wrapped non-chain call with block lambda argument
    public void transformMethodsWithBlockLambda(
            java.util.List actualMethods,
            java.util.Set forcePublic
    ) {
        java.util.List methods = CollectionUtils.transform(actualMethods, value -> {
            java.lang.reflect.Method method = (java.lang.reflect.Method) value;
            int modifiers = Constants.ACC_FINAL
                    | (method.getModifiers()
                    & ~Constants.ACC_ABSTRACT
                    & ~Constants.ACC_NATIVE
                    & ~Constants.ACC_SYNCHRONIZED);
            if (forcePublic.contains(MethodWrapper.create(method))) {
                modifiers = (modifiers & ~Constants.ACC_PROTECTED) | Constants.ACC_PUBLIC;
            }
            return ReflectUtils.getMethodInfo(
                    method,
                    modifiers
            );
        });
    }

    // Scenario 48: Assert string chunking should split at word boundaries
    public void assertChunkBoundaryWordSplit(boolean enabled) {
        assert enabled : 
                "legacyField and items must be populated before calling assertChunkBoundaryWordSplit in "
                + "production systems with strict validation rules enabled and mandatory audit logging";
    }

    // Scenario 49: Break after '=' while keeping RHS on one continuation line
    public void initializerBreakAfterEqualsSingleLineRhs() {
        java.util.function.Function<java.util.Map<String, Integer>, Integer> longNamedMapper =
                map -> map.getOrDefault(
                        "ab",
                        0
        );
        System.out.println(longNamedMapper.apply(java.util.Collections.emptyMap()));
    }

    // Scenario 50: Wrapped argument alignment (continuation indent, not method-name alignment)
    public void wrappedArgumentAlignmentRegression() {
        saveWithVeryLongMethodNameForAlignmentRegression(
                "alpha-alpha-alpha-alpha",
                "beta-beta-beta-beta",
                "gamma-gamma-gamma-gamma",
                "delta-delta-delta-delta"
        );
        new VeryLongArgumentCarrierForAlignmentRegression(
                "first-first-first",
                "second-second-second",
                "third-third-third",
                "fourth-fourth-fourth"
        );
    }

    // Scenario 51: Deeply nested chained calls (2-3 levels)
    public boolean deeplyNestedChainOperations(String query) {
        return items
            .stream()
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .map(s -> s
                .toLowerCase()
                .chars()
                .mapToObj(ch -> String.valueOf((char) ch))
                .collect(Collectors.joining())
                .trim())
            .filter(s -> s.length() > 3)
            .map(s -> Arrays
                .stream(s.split("-"))
                .map(String::trim)
                .filter(part -> !part.isBlank())
                .map(part -> part
                    .toLowerCase()
                    .replace(
                            "_",
                            ""
                    )
                    .replace(
                            ".",
                            ""
                    )
                    .substring(
                            0,
                            Math.min(
                                    part.length(),
                                    12
                            )
                    ))
                .collect(Collectors.joining("-")))
            .map(s -> Arrays
                .stream(s.split(":"))
                .map(segment -> segment
                    .trim()
                    .toLowerCase())
                .collect(Collectors.joining(":")))
            .anyMatch(s -> s.contains(query
                        .toLowerCase()
                        .trim())
                    && s
                        .chars()
                        .mapToObj(c -> String.valueOf((char) c))
                        .collect(Collectors.joining())
                        .startsWith(query
                            .substring(
                                    0,
                                    Math.min(
                                            query.length(),
                                            3
                                    )
                            )
                            .toLowerCase()));
    }

    // Scenario 52: Nested lambda call should avoid dangling ')' before ';'
    public void nestedLambdaWarnCallWrapping() {
        cappedLogNoCustomerData(l -> l.warn(
                "Bad thing happened and we have lots of information to tell you in this warning payload",
                new IllegalStateException(
                        "Bad thing happened and this diagnostic stack summary is also intentionally very long to force wrapping"
                )
        ));
    }

    // Scenario 53: Interface extends clause with many super-interfaces
    interface VeryLongExtendsClauseScenario53
            extends
                    java.io.Serializable,
                    java.lang.Cloneable,
                    java.util.function.Supplier<String>,
                    java.util.function.Consumer<String>,
                    java.util.concurrent.Callable<String>,
                    java.util.Comparator<String>,
                    java.util.function.Predicate<String>
    {
    }

    static final class VeryLongArgumentCarrierForAlignmentRegression {
        VeryLongArgumentCarrierForAlignmentRegression(
                String a,
                String b,
                String c,
                String d
        ) {
        }
    }

    // Scenario 54: Nested wrapped calls — inner ')' must stack continuation indent (not flush with outer call)
    public void nestedWrappedCallInnerListContinuationScenario54(String issueKey) {
        auditLogSuccessWithMessageScenario54(
                i18nGetTextScenario54(
                        UpdateALItemsConversationExecutionStatusScenario54.SUCCESS.getI18nKeyScenario54(),
                        resultGetNameScenario54(),
                        issueKey
                ),
                ""
        );
    }

    // Scenario 55: Consecutive line comments before first field in a type body (no blank line between comments)
    static final class ConsecutiveLineCommentsBeforeFieldScenario55 {
        // showroom scenario 55 comment a
        // showroom scenario 55 comment b
        private static final int FLAGS_SCENARIO55 = 1;
    }

    // Scenario 56: Wrapped call with comments interleaved in argument list
    public String scenario56WrappedCommentsInArgumentList() {
        return mergeSymbolicScenario56Arguments(
                "showroom-scenario-56-arg-alpha-long-symbolic-prefix",
                // Comment between positional arguments anchors ordering across format(format(x)) passes
                "showroom-scenario-56-arg-bravo-long-symbolic-middle",
                "showroom-scenario-56-arg-charlie-long-symbolic-near-tail",
                // Trailing-arg comment anchors the delimiter region before closing paren formatting
                "showroom-scenario-56-arg-delta-long-symbolic-suffix"
                // Closing-list comment remains inside the call
        );
    }

    public String scenario56DistinctLineCommentsOnCallAndArgument(
            String value,
            String suffix
    ) {
        return value
            // This comment describes the concat call.
            .concat(
                    // This comment describes its argument.
                    suffix)
            .trim();
    }

    public String scenario56DistinctBlockCommentsOnCallAndArgument(
            String value,
            String suffix
    ) {
        return value
            /* This comment describes the concat call. */
            .concat(
                    /* This comment describes its argument. */
                    suffix)
            .trim();
    }

    public String scenario56TrailingLineCommentAfterSoleArgument(
            String value,
            String suffix
    ) {
        return value
            .concat(suffix
            // This comment follows the sole argument.
            )
            .trim();
    }

    public String scenario56TrailingBlockCommentAfterSoleArgument(
            String value,
            String suffix
    ) {
        return value
            .concat(suffix /* This comment follows the sole argument. */)
            .trim();
    }

    public long scenario56InlineCommentsInEmptyCalls() {
        return items
            .stream(/* All items. */)
            .count(/* Count items. */);
    }

    public String scenario56InlineCommentsBetweenTokens() {
        String /* domain */ serviceName = null /* use default */;
        return mergeSymbolicScenario56Arguments(
                null /* serviceName */,
                serviceName /* serviceName */,
                "operation",
                "resource"
        ) /* combined */; /* result */ // Keep this result suffix after the semicolon.
    }

    private String mergeSymbolicScenario56Arguments(
            String alpha,
            String bravo,
            String charlie,
            String delta
    ) {
        return alpha + bravo + charlie + delta;
    }

    @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
    @java.lang.annotation.Target({java.lang.annotation.ElementType.METHOD})
    private @interface Scenario57Shelf {
        /**
         * Token bucket with long literals that stress-wrap inside annotation parentheses.
         */
        String[] descriptors();
    }

    // Scenario 57: Annotation declarations, nested members, arrays, mixed comments inside array literals
    @Scenario57Shelf(descriptors = {
            "showroom-scenario57-descriptor-alpha-symbolic-handle",
            /*
             * Annotation array element block commentary must stay anchored when lists wrap across lines.
             */
            "showroom-scenario57-descriptor-bravo-symbolic-handle" /* descriptor */,
            "showroom-scenario57-descriptor-charlie-symbolic-handle" /* descriptor */
            // Closing-array comment remains inside the annotation value
    }) /* shelf */
    @SuppressWarnings({
            "deprecation",
            "unchecked",
            "rawtypes",
            "unused"
    }) // Warning categories.
    public void scenario57AnnotatedMethodWithBuckets() {}

    // Scenario 58: Nested array initializers with line and block comments between elements
    public static final String[][] SCENARIO58_TABLE = new String[][] {
            {
                    "showroom-scenario58-r0-c0-extra-long-handle",
                    "showroom-scenario58-r0-c1-extra-long-handle",
                    "showroom-scenario58-r0-c2-extra-long-handle"
            },
            {
                    // row comment before first cell keeps row grouping visible when initializer wraps
                    "showroom-scenario58-r1-c0-extra-long-handle",
                    /*
                     * intra-row block anchors between cells when commas wrap independently 
                     */
                    "showroom-scenario58-r1-c1-extra-long-handle",
                    "showroom-scenario58-r1-c2-extra-long-handle"
            },
            {
                    // This row is intentionally empty.
                    /* Keep comments inside the empty initializer. */
            }
    };

    // Scenario 59: Enum with long implements list (additional Java 17+ record echoes implements clause in sibling trees)
    enum Scenario59PipelineStage
            implements
                    Runnable,
                    java.util.function.Supplier<String>,
                    java.util.function.Predicate<Scenario59PipelineStage>,
                    java.util.function.Consumer<Object>,
                    java.util.concurrent.Callable<Scenario59PipelineStage>,
                    java.util.Comparator<Scenario59PipelineStage>
    {
        ALPHA,
        BRAVA;
        @Override
        public void run() {}

        @Override
        public String get() {
            return name();
        }

        @Override
        public boolean test(Scenario59PipelineStage candidate) {
            return candidate != null
                    && candidate.ordinal() >= ordinal();
        }

        @Override
        public void accept(Object ignored) {}

        @Override
        public Scenario59PipelineStage call() {
            return ALPHA;
        }

        @Override
        public int compare(
                Scenario59PipelineStage lhs,
                Scenario59PipelineStage rhs
        ) {
            return Integer.compare(
                    lhs.ordinal(),
                    rhs.ordinal()
            );
        }
    }

    record Scenario59ShipmentLedger(
            java.util.Optional<String> ledgerKeyPlaceholderExtraLongSymbolicHandle,
            java.time.Instant capturedAtSymbolicInstantHandlePlaceholderExtraTail
    )
            implements
                    Comparable<Scenario59ShipmentLedger>,
                    java.io.Serializable,
                    java.util.function.Supplier<String>,
                    Runnable
    {
        @Override
        public int compareTo(Scenario59ShipmentLedger peer) {
            return ledgerKeyPlaceholderExtraLongSymbolicHandle
                .orElse("")
                .compareTo(peer.ledgerKeyPlaceholderExtraLongSymbolicHandle.orElse(""));
        }

        @Override
        public String get() {
            return ledgerKeyPlaceholderExtraLongSymbolicHandle.orElse("")
                    + capturedAtSymbolicInstantHandlePlaceholderExtraTail.toString();
        }

        @Override
        public void run() {}
    }

    static abstract class Scenario60LongCtorHeadroom {
        Scenario60LongCtorHeadroom(
                String alphaExtraLongSymbolicHandle,
                String bravoExtraLongSymbolicHandle,
                String charlieExtraLongSymbolicHandle,
                String deltaExtraLongSymbolicHandle,
                String echoExtraLongSymbolicHandle,
                String foxtrotExtraLongSymbolicHandle,
                String golfExtraLongSymbolicHandle,
                String hotelExtraLongSymbolicHandle
        ) {
        }

        abstract void touch();
    }

    // Scenario 60: Anonymous subclass with a very long super(...) argument list
    public Scenario60LongCtorHeadroom scenario60AnonymousSubclassWithLongCtorArgumentList() {
        return new Scenario60LongCtorHeadroom(
                "showroom-scenario60-alpha-extra-long-symbolic-handle-tail",
                "showroom-scenario60-bravo-extra-long-symbolic-handle-tail",
                "showroom-scenario60-charlie-extra-long-symbolic-handle-tail",
                "showroom-scenario60-delta-extra-long-symbolic-handle-tail",
                "showroom-scenario60-echo-extra-long-symbolic-handle-tail",
                "showroom-scenario60-foxtrot-extra-long-symbolic-handle-tail",
                "showroom-scenario60-golf-extra-long-symbolic-handle-tail",
                "showroom-scenario60-hotel-extra-long-symbolic-handle-tail"
        ) {
            @Override
            void touch() {}
        };
    }

    // Scenario 61: Explicit generic instantiation combined with cascaded method references
    public java.util.SortedSet<String> scenario61ParameterizedCallsAndMethodRefs() {
        java.util.Comparator<String> comparatorForScenario61ExtraLongSymbolicTail = java.util.Comparator
            .<String>nullsFirst(String::compareToIgnoreCase)
            .thenComparing(String::length)
            .thenComparingInt(String::hashCode);
        return items
            .parallelStream()
            .<String>map(Function
                .<String, String>identity()
                .andThen(String::trim))
            .filter(s -> s != null
                    && !s
                        .trim()
                        .isEmpty())
            .collect(java.util.stream.Collectors.<String, java.util.TreeSet<String>>toCollection(() -> new java.util.TreeSet<>(
                    comparatorForScenario61ExtraLongSymbolicTail
            )));
    }

    // Scenario 62: Chained instanceof guards with explicit casts (pattern-matching overload appears on Java 17+ trees)
    public boolean scenario62InstanceofCastBooleanChain(
            Object maybeText,
            Number maybeCardinality
    ) {
        return maybeText instanceof String
                && maybeCardinality instanceof Integer
                && legacyField != null
                && ((String) maybeText).startsWith("showroom-scenario62-prefix-extra-long-symbolic-handle")
                && ((Integer) maybeCardinality).intValue() > ((String) maybeText).length()
                && ((String) maybeText).regionMatches(
                        0,
                        legacyField,
                        0,
                        Math.min(
                                legacyField.length(),
                                9
                        )
                );
    }

    // Scenario 62b: Pattern matching instanceof inside long boolean chains (Java 17+ syntax)
    public boolean scenario62PatternInstanceofBooleanChain(
            Object maybeText,
            Object maybeNumeric
    ) {
        return maybeText instanceof String text
                && maybeNumeric instanceof Integer count
                && legacyField != null
                && text.regionMatches(
                        0,
                        legacyField,
                        0,
                        Math.min(
                                legacyField.length(),
                                9
                        )
                )
                && count > text.length()
                && text
                    .lines()
                    .count() >= 1L;
    }

    // Scenario 63: Nested lambdas crossing scheduling and per-element iteration
    public void scenario63NestedLambdasFanout() {
        items.forEach(outerLine -> executorService.submit(() -> items
            .stream()
            .filter(inner -> inner != null
                    && inner.compareTo(outerLine) != 0)
            .forEach(innerLine -> {
                Runnable scoped = () -> System.out.println(innerLine + outerLine + showroomScenario63Tail());
                scoped.run();
            })));
    }

    private static String showroomScenario63Tail() {
        return "-showroom-scenario63-nested-tail-extra-long-symbolic-handle";
    }

    // Scenario 64: Try / catch / finally with commentary between resources and handlers
    public void scenario64TryCatchFinallyWithComments(
            Path source,
            Path destination
    ) throws IOException {
        try (
                // scenario64 head comment anchors the try-with-resources open layout across trees
                FileInputStream scenario64Input = new FileInputStream(source.toFile());
                /*
                 * scenario64 spacer between declarators stresses wrapped resource indentation.
                 */
                FileOutputStream scenario64Output = new FileOutputStream(destination.toFile());
                BufferedInputStream scenario64Buffered = new BufferedInputStream(scenario64Input)
        ) {
            byte[] buffer = new byte[4096];
            int copied;
            while ((copied = scenario64Buffered.read(buffer)) != -1) {
                scenario64Output.write(
                        buffer,
                        0,
                        copied
                );
            }
        } catch (IOException | IllegalStateException e) {
            logError(
                    "scenario64-io-state-extra-long-handle",
                    e
            );
        } catch (RuntimeException e) {
            throw e;
        } finally {
            // scenario64 tail commentary anchors finally clause separation from catch blocks above
            loadData();
        }
    }

    // Scenario 65: Classic switch statements (switch expressions live on Java 17+ trees only)
    public String scenario65ClassicEnumSwitch(Priority scenario65Priority) {
        switch (scenario65Priority) {
            case LOW:
                return "low-showroom-scenario65-classic-enum-extra-long-symbolic-handle";
            case MEDIUM:
                return "medium-showroom-scenario65-classic-enum-extra-long-symbolic-handle";
            case HIGH:
                return "high-showroom-scenario65-classic-enum-extra-long-symbolic-handle";
            case CRITICAL:
                return "critical-showroom-scenario65-classic-enum-extra-long-symbolic-handle";
            default:
                throw new IllegalStateException("showroom-scenario65-enum-default-extra-long-symbolic-handle");
        }
    }

    public int scenario65ClassicIntSwitch(int scenario65StatusCode) {
        switch (scenario65StatusCode) {
            case 100:
                return 1;
            case 200:
                return 2;
            case 404:
                return 4;
            case 503:
                return 5;
            default:
                return 0;
        }
    }

    public String scenario65SwitchExpressionBranches(String scenario65MetricHandle) {
        return switch (scenario65MetricHandle) {
            case "alpha-showroom-scenario65-metric-extra-long-handle" -> "A";
            case "bravo-showroom-scenario65-metric-extra-long-handle" -> "B";
            case "charlie-showroom-scenario65-metric-extra-long-handle" -> "C";
            default -> scenario65MetricHandle == null
                    ? "unknown-showroom-scenario65-default-extra-long-handle"
                    : scenario65MetricHandle.toUpperCase(java.util.Locale.ROOT);
        };
    }

    // Scenario 66: Fluent stream chains stretched across wide nested ternary branches
    public long scenario66FluentStreamsInsideTernary(boolean prioritizeLegacy) {
        return prioritizeLegacy
                ? (legacyField != null
                ? items
                    .stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(String::toLowerCase)
                    .distinct()
                    .count()
                : 0L)
                : items
                    .parallelStream()
                    .map(String::trim)
                    .sorted(String.CASE_INSENSITIVE_ORDER.reversed())
                    .mapToLong(String::hashCode)
                    .sum();
    }

    // Scenario 68: Static initializer block with long multi-statement body
    static final class Scenario68StaticInitializerHolder {
        static final java.util.Map<String, java.util.List<String>> SCENARIO68_TABLE =
                new java.util.HashMap<String, java.util.List<String>>();

        static {
            SCENARIO68_TABLE.put(
                    "alpha-showroom-scenario68-extra-long-symbolic-handle",
                    java.util.Arrays.asList(
                            "showroom-scenario68-alpha-payload-extra-long-symbolic-handle-one",
                            "showroom-scenario68-alpha-payload-extra-long-symbolic-handle-two"
                    )
            );
            SCENARIO68_TABLE.put(
                    "bravo-showroom-scenario68-extra-long-symbolic-handle",
                    java.util.Arrays.asList(
                            "showroom-scenario68-bravo-payload-extra-long-symbolic-handle-one",
                            "showroom-scenario68-bravo-payload-extra-long-symbolic-handle-two"
                    )
            );
            if (SCENARIO68_TABLE.size() < 2) {
                throw new IllegalStateException("scenario68-static-init-extra-long-symbolic-handle");
            }
        }
    }

    // Scenario 69: Instance initializer block with long multi-statement body
    static final class Scenario69InstanceInitializerHolder {
        final java.util.List<String> scenario69TagsExtraLongSymbolicHandle = new java.util.ArrayList<String>();

        {
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-alpha"
            );
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-bravo"
            );
            scenario69TagsExtraLongSymbolicHandle.add(
                    "showroom-scenario69-instance-init-extra-long-symbolic-handle-charlie"
            );
            if (scenario69TagsExtraLongSymbolicHandle.isEmpty()) {
                throw new IllegalStateException("scenario69-instance-init-extra-long-symbolic-handle");
            }
        }
    }

    // Scenario 70: Method references to constructor and array constructor in stream chains
    public String[] scenario70MethodReferencesToConstructorAndArrayConstructor() {
        return items
            .stream()
            .filter(java.util.Objects::nonNull)
            .map(StringBuilder::new)
            .map(StringBuilder::toString)
            .map(String::trim)
            .toArray(String[]::new);
    }

    // Scenario 71: Method with long throws clause (multiple distinct exception types)
    public void scenario71MethodWithLongThrowsClause(String inputExtraLongSymbolicHandle)
            throws
                    java.io.IOException,
                    java.lang.IllegalStateException,
                    java.lang.IllegalArgumentException,
                    java.lang.UnsupportedOperationException,
                    java.util.concurrent.TimeoutException,
                    java.lang.ClassNotFoundException {
        if (inputExtraLongSymbolicHandle == null) {
            throw new IllegalArgumentException("scenario71-input-extra-long-symbolic-handle");
        }
    }

    // Scenario 72: Constructor with long parameter list and throws clause
    static final class Scenario72ConstructorWithThrowsClause {
        Scenario72ConstructorWithThrowsClause(
                String alphaExtraLongSymbolicHandle,
                String bravoExtraLongSymbolicHandle,
                int charlieExtraLongSymbolicHandle,
                long deltaExtraLongSymbolicHandle,
                java.util.List<String> echoExtraLongSymbolicHandle
        )
                throws
                        java.io.IOException,
                        java.lang.IllegalStateException,
                        java.util.concurrent.TimeoutException,
                        java.lang.ClassNotFoundException {
            if (alphaExtraLongSymbolicHandle == null) {
                throw new IllegalArgumentException(bravoExtraLongSymbolicHandle);
            }
        }
    }

    // Scenario 73: Long chain of cast expressions traversing nested generic data
    public int scenario73CastChainsAcrossNestedGenerics(Object payloadExtraLongSymbolicHandle) {
        return ((java.lang.Number) ((java.util.Map.Entry<?, ?>) ((java.util.List<?>) payloadExtraLongSymbolicHandle)
                    .get(0))
                    .getValue())
                    .intValue()
                + ((java.lang.CharSequence) ((java.util.Map.Entry<?, ?>) ((java.util.List<?>) payloadExtraLongSymbolicHandle)
                    .get(1))
                    .getKey())
                    .length();
    }

    // Scenario 74: Labeled break/continue in nested loops with long label identifier
    public int scenario74LabeledBreakContinueInNestedLoops(int[][] dataExtraLongSymbolicHandle) {
        int total = 0;
        showroomScenario74OuterLoopExtraLongLabelHandle: for (
                int outerIndex = 0;
                outerIndex < dataExtraLongSymbolicHandle.length;
                outerIndex++) {
            for (int innerIndex = 0; innerIndex < dataExtraLongSymbolicHandle[outerIndex].length; innerIndex++) {
                if (dataExtraLongSymbolicHandle[outerIndex][innerIndex] < 0) {
                    continue showroomScenario74OuterLoopExtraLongLabelHandle;
                }
                if (dataExtraLongSymbolicHandle[outerIndex][innerIndex] > 1000000) {
                    break showroomScenario74OuterLoopExtraLongLabelHandle;
                }
                total += dataExtraLongSymbolicHandle[outerIndex][innerIndex];
            }
        }
        return total;
    }

    // Scenario 75: Varargs parameter at declaration and a call site that wraps
    public String scenario75VarargsParameterListAtDeclarationAndCallSite(
            String headExtraLongSymbolicHandle,
            String middleExtraLongSymbolicHandle,
            String... trailingExtraLongSymbolicHandles
    ) {
        return headExtraLongSymbolicHandle
                + middleExtraLongSymbolicHandle
                + java.util.Arrays.toString(trailingExtraLongSymbolicHandles);
    }

    public String scenario75VarargsCallSiteWithLongArguments() {
        return scenario75VarargsParameterListAtDeclarationAndCallSite(
                "alpha-showroom-scenario75-extra-long-symbolic-handle",
                "bravo-showroom-scenario75-extra-long-symbolic-handle",
                "charlie-showroom-scenario75-extra-long-symbolic-handle",
                "delta-showroom-scenario75-extra-long-symbolic-handle",
                "echo-showroom-scenario75-extra-long-symbolic-handle"
        );
    }

    // Scenario 76: Lambda returning lambda (curried) with long parameter handles
    public java.util.function.Function<String, java.util.function.Function<String, String>> scenario76CurriedLambdaWithLongHandles() {
        return prefixExtraLongSymbolicHandle -> suffixExtraLongSymbolicHandle -> prefixExtraLongSymbolicHandle
                + ":"
                + suffixExtraLongSymbolicHandle
                + ":showroom-scenario76-curried-lambda-tail";
    }

    // Scenario 77: Enum with abstract method overridden in per-constant body
    enum Scenario77AbstractEnumStrategy {
        EAGER_SCENARIO77_EXTRA_LONG_SYMBOLIC_HANDLE {
            @Override
            public String describe(String inputExtraLongSymbolicHandle) {
                return "eager:"
                        + inputExtraLongSymbolicHandle.toUpperCase(java.util.Locale.ROOT)
                        + ":showroom-scenario77-eager-tail";
            }
        },
        LAZY_SCENARIO77_EXTRA_LONG_SYMBOLIC_HANDLE {
            @Override
            public String describe(String inputExtraLongSymbolicHandle) {
                return inputExtraLongSymbolicHandle == null
                        ? "lazy:absent:showroom-scenario77-lazy-tail"
                        : "lazy:"
                        + inputExtraLongSymbolicHandle.toLowerCase(java.util.Locale.ROOT)
                        + ":showroom-scenario77-lazy-tail";
            }
        };
        public abstract String describe(String inputExtraLongSymbolicHandle);
    }

    // Scenario 78: Sealed class with long permits clause and final subclasses
    static sealed class Scenario78SealedHierarchyRoot
            permits Scenario78SealedHierarchyRoot.AlphaExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.BravoExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.CharlieExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.DeltaExtraLongSymbolicHandle,
                    Scenario78SealedHierarchyRoot.EchoExtraLongSymbolicHandle
    {
        protected final String tagExtraLongSymbolicHandle;

        Scenario78SealedHierarchyRoot(String tagExtraLongSymbolicHandle) {
            this.tagExtraLongSymbolicHandle = tagExtraLongSymbolicHandle;
        }

        static final class AlphaExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            AlphaExtraLongSymbolicHandle() {
                super("alpha-showroom-scenario78-tail");
            }
        }

        static final class BravoExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            BravoExtraLongSymbolicHandle() {
                super("bravo-showroom-scenario78-tail");
            }
        }

        static final class CharlieExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            CharlieExtraLongSymbolicHandle() {
                super("charlie-showroom-scenario78-tail");
            }
        }

        static final class DeltaExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            DeltaExtraLongSymbolicHandle() {
                super("delta-showroom-scenario78-tail");
            }
        }

        static final class EchoExtraLongSymbolicHandle extends Scenario78SealedHierarchyRoot {
            EchoExtraLongSymbolicHandle() {
                super("echo-showroom-scenario78-tail");
            }
        }
    }

    // Scenario 79: Local record and local class declared inside a method body
    public String scenario79LocalRecordAndLocalClassInsideMethodBody(String inputExtraLongSymbolicHandle) {
        record Scenario79LocalRecordExtraLongSymbolicHandle(
                String tagExtraLongSymbolicHandle,
                int rankExtraLongSymbolicHandle
        ) {
            String describe() {
                return tagExtraLongSymbolicHandle
                        + ":"
                        + rankExtraLongSymbolicHandle
                        + ":showroom-scenario79-local-record-tail";
            }
        }
        class Scenario79LocalClassExtraLongSymbolicHandle {
            String prefixExtraLongSymbolicHandle = "showroom-scenario79-local-class-prefix-extra-long-handle";

            String compose(String suffixExtraLongSymbolicHandle) {
                return prefixExtraLongSymbolicHandle
                        + ":"
                        + suffixExtraLongSymbolicHandle
                        + ":showroom-scenario79-local-class-tail";
            }
        }
        var localRecord = new Scenario79LocalRecordExtraLongSymbolicHandle(
                inputExtraLongSymbolicHandle,
                inputExtraLongSymbolicHandle == null ? 0 : inputExtraLongSymbolicHandle.length()
        );
        var localClass = new Scenario79LocalClassExtraLongSymbolicHandle();
        return localRecord.describe() + "/" + localClass.compose(inputExtraLongSymbolicHandle);
    }

    // Scenario 80: Enum with a plain constant alongside per-constant anonymous bodies, constructor arguments, and trailing members
    enum Scenario80MixedConstantBodiesEnumStrategy {
        SIMPLE_SCENARIO80,
        OVERRIDE_SCENARIO80 {
            void run() {
                return;
            }
        },
        WITH_ARGS_SCENARIO80(1) {
            void run() {
                return;
            }
        };
        private final int code;

        Scenario80MixedConstantBodiesEnumStrategy() {
            this(0);
        }

        Scenario80MixedConstantBodiesEnumStrategy(int code) {
            this.code = code;
        }

        void base() {
            return;
        }
    }

    // Scenario 82: Annotation with several long string pairs wraps its pairs before any string literal is split
    @Generated(
            value = "com.amazing.super.awesome.CodeGenerator",
            date = "2026-10-21T02:26:43Z",
            comments = "I've always wanted to be cool"
    )
    static class Scenario82GeneratedAnnotationWrap {
    }

    @SuppressWarnings(
            value = "this particular suppression token is intentionally long to overflow the line limit when "
            + "inline now or wrapped"
    )
    static class Scenario82SinglePairAnnotationWrap {
    }

    @SuppressWarnings(
            "this particular suppression token is intentionally long to overflow the line limit when "
            + "inline now or wrapped"
    )
    static class Scenario82SingleMemberAnnotationWrap {
    }

    // Scenario 83: Isolated surrogate code units in char literals are re-emitted as Unicode escapes
    private char scenario83HighSurrogate = '\uD801';
    private char scenario83LowSurrogate = '\uDC01';
    // Scenario 84: Escaped NUL and surrogate escapes in Javadoc, block, and line comments stay printable
    /**
     * Scenario 84 Javadoc: an escaped NUL stays printable: {@code \u0000}
     */
    private int scenario84JavadocEscapedNul;
    /* Scenario 84 block comment: surrogate escape stays escaped: \uD801 and NUL \u0000 */
    private int scenario84BlockCommentEscapes;
    // Scenario 84 line comment: NUL \u0000 and low surrogate \uDC01 stay escaped
    private int scenario84LineCommentEscapes;
    // Scenario 85: Escaped string literals are measured at escaped width and wrap without splitting an escape
    private static final String[] SCENARIO85_TERMINAL_COLORS = {
            "\u001B[31m",
            "\u001B[32m",
            "\u001B[33m",
            "\u001B[34m",
            "\u001B[35m",
            "\u001B[36m",
            "\u001B[37m",
            "\u001B[0m"
    };

    enum UpdateALItemsConversationExecutionStatusScenario54 {
        SUCCESS;
        String getI18nKeyScenario54() {
            return "format.showcase.scenario54.key";
        }
    }

    private void auditLogSuccessWithMessageScenario54(
            String message,
            String extra
    ) {}

    private String i18nGetTextScenario54(
            String i18nKey,
            String displayName,
            String issueKey
    ) {
        return i18nKey + displayName + issueKey;
    }

    private String resultGetNameScenario54() {
        return "name";
    }

    // Scenario 81: Consecutive line comments between fluent method calls
    public String scenario81ChainWithConsecutiveLineComments(String input) {
        return input
            .trim()
            // Remove surrounding whitespace before normalising the text.
            // Keep both explanation lines beside the next call.
            .toLowerCase(java.util.Locale.ROOT)
            // Preserve this separate single-line comment too.
            .replace(
                    " ",
                    "-"
            );
    }

    // Scenario 86: Trailing line comments in array initializers print once, after each row's final value
    public static final int[] SCENARIO86_ROWS = {
            1,
            2, // first row
            3,
            4 // second row
    };
    private static final byte[] SCENARIO86_RANGES = {
            (byte) 0x0A,
            0,
            0,
            0,
            /**/ (byte) 0xFF,
            0,
            0,
            0, // 10.0.0.0/8
            (byte) 0xAC,
            (byte) 0x10,
            0,
            0,
            /**/ (byte) 0xFF,
            (byte) 0xF0,
            0,
            0 // 172.16.0.0/12
    };

    public String[] scenario86MixedSeparators() {
        String[] separators = {
                "alpha",
                "beta", /* first */ /* middle */ // second
                "gamma",
                "delta" // third
        };
        return separators;
    }

    // Placeholder methods
    private void validate(String locale) {}

    private List<String> getColumns() {
        return List.of(
                "id",
                "name"
        );
    }

    private String getTableName() {
        return "users";
    }

    private String buildWhereClause() {
        return "active = true";
    }

    private String getOrderColumn() {
        return "name";
    }

    private int getLimit() {
        return 100;
    }

    private void loadData() {}

    private Object processData() {
        return null;
    }

    private Object transformResult(
            Object r,
            Object o
    ) {
        return r;
    }

    private Object getDefaultOptions() {
        return null;
    }

    private void saveResult(Object r) {}

    private void notifyListeners(Object r) {}

    private void logError(
            String msg,
            Throwable t
    ) {}

    private void saveWithVeryLongMethodNameForAlignmentRegression(
            String a,
            String b,
            String c,
            String d
    ) {}

    private void cappedLogNoCustomerData(java.util.function.Consumer<AuditLogger> consumer) {}

    private String fetchAndProcess(String url) {
        return "processed: " + url;
    }

    private String fetchUserName(String userId) {
        return "User " + userId;
    }

    private List<String> fetchUserOrders(String userId) {
        return List.of();
    }

    private double fetchUserBalance(String userId) {
        return 0.0;
    }

    interface AuditLogger {
        void warn(
                String message,
                Throwable throwable
        );
    }
}
