# Spring Boot walkthrough

The [POM](../pom.xml) inherits dependency and plugin management from Spring Boot, compiles with Java 21 and declares MVC, Thymeleaf, Actuator, validation and persistence starters. Maven Wrapper selects Maven and the build resolves application dependencies. Verify the JDK and cache using the [portable preflight](TESTING.md).

```mermaid
flowchart LR
    Maven["Maven verify"] --> Tests["Compile and test"]
    Maven --> Jar["Executable JAR"]
    Jar --> JVM["JVM and Boot launcher"]
    JVM --> App["SpringApplication.run"]
    App --> Context["Configure ApplicationContext and beans"]
    Context --> Server["Start embedded Tomcat"]
```

The Boot plugin packages the launcher, application classes and resources under `BOOT-INF/classes`, and nested dependencies under `BOOT-INF/lib`. `java -jar` uses the manifest's launcher, which builds a class loader for nested JARs and invokes the start class. [TripCraftApplication](../src/main/java/com/tripcraft/TripCraftApplication.java) calls `SpringApplication.run`.

Spring prepares the environment and creates a servlet `ApplicationContext`. Component scanning starts at `com.tripcraft`. Auto-configuration evaluates classes, configuration and existing beans before supplying infrastructure. The framework instantiates beans and resolves constructor dependencies from the context. This is inversion of control. Initialization callbacks run before the bean serves requests. Shutdown callbacks release resources when the context closes. Embedded Tomcat and the MVC servlet run in the same process.

```mermaid
sequenceDiagram
    Browser->>Tomcat: GET /sample-itinerary
    Tomcat->>DispatcherServlet: Dispatch request
    DispatcherServlet->>HandlerMapping: Resolve route
    DispatcherServlet->>HandlerAdapter: Bind and invoke
    HandlerAdapter->>ShowcaseController: Invoke mapped method
    ShowcaseController->>SampleItineraryService: Read sample
    SampleItineraryService-->>ShowcaseController: Immutable itinerary
    ShowcaseController-->>DispatcherServlet: Model and view name
    DispatcherServlet->>Thymeleaf: Render HTML
    Thymeleaf-->>Browser: Page with local assets
```

[ShowcaseController](../src/main/java/com/tripcraft/showcase/ShowcaseController.java) wires routes to models. [SampleItineraryService](../src/main/java/com/tripcraft/showcase/SampleItineraryService.java) supplies [SampleItinerary](../src/main/java/com/tripcraft/showcase/SampleItinerary.java), which computes decimal budget totals. [TripCurrency](../src/main/java/com/tripcraft/trip/TripCurrency.java) validates ISO countries and formats INR and USD. The persisted trip uses the same policy.

The view resolver renders [Thymeleaf templates](../src/main/resources/templates/showcase/home.html) with [shared layout fragments](../src/main/resources/templates/fragments/site.html). Spring MVC serves bundled CSS, JS, images and fonts from static resources. [Configuration](../src/main/resources/application.properties) exposes minimal Actuator health and sanitizes MVC errors.

The [context test](../src/test/java/com/tripcraft/TripCraftApplicationTests.java) verifies database-free startup. [MockMvc tests](../src/test/java/com/tripcraft/showcase/ShowcaseWebTests.java) exercise routes and rendered HTML. [Budget tests](../src/test/java/com/tripcraft/showcase/SampleBudgetTests.java) validate arithmetic without Spring. To debug, first determine whether the fault is a route, controller/model, view name or static resource. Inspect the Boot condition report locally when needed and keep secret configuration out of shared logs. [Persistence walkthrough](PERSISTENCE_WALKTHROUGH.md)
