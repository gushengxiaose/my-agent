# Spring Boot 面试题

## 1. 什么是 Spring Boot？

分类：Spring Boot
难度：简单
标签：Spring Boot, 自动装配
关键词：脚手架, 约定大于配置, starter

### 简短回答
Spring Boot 是 Spring 的脚手架，通过自动装配把开发从繁琐配置中解放出来，遵循"约定大于配置"，快速搭建可运行的 Spring 应用。

### 详细回答
- **自动装配**：不用手写 XML 配数据源、MVC、事务，加个 @SpringBootApplication，main 跑 SpringApplication.run() 即可。
- **约定大于配置**：默认静态资源放 /static、内嵌 Tomcat 监听 8080，需要改再用 application.properties/yml 覆盖。
- **依赖管理**：spring-boot-starter-parent 统一版本，避免冲突；整合 MyBatis、Redis、Kafka 引入对应 starter 即可。
- **价值**：让微服务架构落地更简单，几十个服务也能快速统一技术栈。
- **注意**：自动装配方便，但不熟悉底层原理时出了问题调试会懵；它不替代 Spring，而是让 Spring 更易上手。

## 2. Spring Boot 的核心特性有哪些？

分类：Spring Boot
难度：简单
标签：Spring Boot, 核心特性
关键词：自动装配, Starter, 内嵌容器, Actuator

### 简短回答
核心特性包括自动装配、起步依赖（Starter）、内嵌容器、Actuator 监控和外部化配置。

### 详细回答
- **自动装配**：加 spring-boot-starter-web 自动配好 Tomcat 和 Spring MVC，靠 @ConditionalOnClass 等条件注解按需生效。
- **起步依赖（Starter）**：把常用依赖版本锁定，如 spring-boot-starter-data-jpa、actuator。
- **内嵌容器**：内嵌 Tomcat/Jetty/Undertow，直接 java -jar 启动，不必打 WAR 扔外部容器。
- **Actuator**：/actuator/health 看健康、/actuator/metrics 查 JVM 指标，配合 Prometheus + Grafana 做监控。
- **外部化配置**：application.yml 里 spring.profiles.active=prod 切换多环境。
- **@SpringBootApplication**：组合了 @Configuration、@EnableAutoConfiguration、@ComponentScan。

## 3. Spring Boot 是如何通过 main 方法启动 web 项目的？

分类：Spring Boot
难度：中等
标签：Spring Boot, 启动, 内嵌容器
关键词：SpringApplication.run, 内嵌 Tomcat, 上下文

### 简短回答
main 方法靠 SpringApplication.run() 完成启动：推断应用类型、加载初始化器、创建 Web 上下文，刷新时自动装配并启动内嵌 Web 服务器。

### 详细回答
- **SpringApplication.run()**：推断应用类型（是否引入 Tomcat/Jetty）、加载 META-INF/spring.factories 里的初始化器和监听器、创建上下文。
- **Web 上下文**：创建 AnnotationConfigServletWebServerApplicationContext，它知道怎么启动内嵌服务器。
- **内嵌容器启动**：刷新阶段触发 ServletWebServerFactoryAutoConfiguration，按 classpath 选 Tomcat；① 找 ServletWebServerFactory 类型的 Bean ② 获取 WebServer 实例 ③ 调 webServer.start() 启动容器。
- **本质**：自动装配 + 内嵌容器 + 特殊上下文联动，加 spring-boot-starter-web 启动即拉起监听 8080 的服务。

## 4. 如何理解 Spring Boot 中的 starter？

分类：Spring Boot
难度：中等
标签：Spring Boot, Starter
关键词：依赖描述符, 自动配置, 条件注解

### 简短回答
starter 是一组依赖描述符，帮快速集成某功能模块并锁定版本；真正自动配置由对应 autoconfigure 模块按条件注解完成。

### 详细回答
- **命名规范**：spring-boot-starter-xxx，第三方如 mybatis-spring-boot-starter。
- **职责分工**：starter 只管理 pom.xml 依赖，不写业务逻辑；自动配置由 spring-boot-autoconfigure 里的 XxxAutoConfiguration 实现（如 RedisAutoConfiguration 创建 RedisTemplate、LettuceConnectionFactory）。
- **条件注解**：@ConditionalOnClass、@ConditionalOnMissingBean，满足条件才生效（如发现 Jedis.class 才配 Jedis 连接工厂）。
- **自定义 starter**：拆成 xxx-spring-boot-starter（空壳引 autoconfigure）和 xxx-spring-boot-autoconfigure（核心配置 + AutoConfiguration.imports 文件）。
- **例子**：spring-boot-starter-web 带 Tomcat、Spring MVC、Jackson；spring-boot-starter-jdbc 配好 DataSource 和 JdbcTemplate。

## 5. SpringBoot 是如何实现自动配置的？

分类：Spring Boot
难度：中等
标签：Spring Boot, 自动配置
关键词：AutoConfiguration.imports, 条件注解, @EnableAutoConfiguration

### 简短回答
启动时扫描 classpath 下 AutoConfiguration.imports 里列的自动配置类，靠条件注解按需生效，@EnableAutoConfiguration 是触发开关。

### 详细回答
- **扫描**：扫描 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports 文件里的自动配置类。
- **条件装配**：每个类带 @ConditionalOnClass、@ConditionalOnMissingBean，满足才生效。
- **例子**：引入 spring-boot-starter-data-redis，classpath 有 LettuceConnectionFactory，且容器没有 RedisTemplate，就自动配好连接池、模板对象。
- **配置优先级**：可用 @AutoConfigureAfter 控制顺序。
- **本质**：@EnableAutoConfiguration 触发整个链路，Nacos、MyBatis-Plus 的 starter 都照这套路。

## 6. 说说 Springboot 的启动流程？

分类：Spring Boot
难度：中等
标签：Spring Boot, 启动流程
关键词：SpringApplication, 环境准备, 上下文, ApplicationReadyEvent

### 简短回答
启动流程：初始化 SpringApplication → 准备环境 → 创建应用上下文 → 扫描加载 Bean → 刷新上下文启动内嵌容器 → 发布 ApplicationReadyEvent。

### 详细回答
- **初始化 SpringApplication**：判断项目类型（Servlet/Reactive），设置默认 ApplicationContextInitializer 和 ApplicationListener。
- **准备环境**：读取 application.yml/properties，支持命令行参数覆盖。
- **创建上下文**：Web 项目创建 AnnotationConfigServletWebServerApplicationContext，能启动内嵌容器。
- **加载 Bean**：@ComponentScan 扫描主类所在包下的组件。
- **刷新上下文**：触发内嵌服务器启动，Tomcat 在 onRefresh() 时被拉起，端口绑定、连接器配置完成。
- **发布事件**：发布 ApplicationReadyEvent，表示服务可接收请求。
- **本质**：一行 run() 背后把自动配置、条件装配、内嵌容器全包了。
