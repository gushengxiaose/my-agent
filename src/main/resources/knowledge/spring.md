# Spring 面试题

## 1. 看过源码吗？说下 Spring 由哪些重要的模块组成？

分类：Spring
难度：中等
标签：Spring, 模块
关键词：spring-core, spring-beans, spring-context, spring-aop

### 简短回答
Spring 是一套组合拳，核心模块包括 spring-core、spring-beans、spring-context（IoC 基石）、spring-aop、spring-jdbc、spring-tx、spring-web/webmvc 等。

### 详细回答
- **IoC 基石**：spring-core 提供底层工具（类型转换、资源抽象）；spring-beans 实现 Bean 定义、配置和生命周期；spring-context 扩展出 ApplicationContext，支持国际化、事件传播。
- **AOP**：spring-aop 基于动态代理实现方法级拦截，@Transactional 和自定义切面都靠它。
- **数据访问**：spring-jdbc 封装 JDBC 操作，spring-tx 统一管理编程式/声明式事务。
- **Web**：spring-web 和 spring-webmvc 处理 HTTP 请求分发、控制器映射、视图解析。
- **表达式**：spring-expression（SpEL）解析注解里的 #{...} 语法。
- **特点**：模块间有明确依赖关系，也能按需引入（如 spring-batch、spring-jms）。

## 2. 什么是 Spring IOC？

分类：Spring
难度：简单
标签：Spring, IOC, 控制反转
关键词：容器, 依赖注入, Bean

### 简短回答
IOC 是把对象创建和依赖管理的控制权从程序反转到容器，由容器实例化对象并注入依赖，我们使用时直接从容器拿。

### 详细回答
- **控制反转**：不再用 new 创建对象，而是把控制权交给容器，容器启动时读取配置（XML/注解）实例化对象放进 IOC 容器。
- **依赖注入（DI）**：对象间的依赖（如 Service 需要 Dao）由容器自动注入，DI 是 IOC 的实现方式。
- **例子**：@Service 标记 UserService、@Repository 标记 UserDao，容器启动时实例化，@Autowired 注入 UserController。
- **作用**：代码松耦合、测试方便（Mock 对象可直接替换真实实现）。
- **注意**：过度依赖隐式注入排查困难，尤其 Bean 冲突或循环依赖时。

## 3. Spring 中的 DI 是什么？

分类：Spring
难度：简单
标签：Spring, DI, 依赖注入
关键词：构造器注入, setter 注入, 字段注入

### 简短回答
DI 是依赖注入，让对象依赖关系由容器管理而非代码硬编码；是 IOC 思想的具体实现。

### 详细回答
- **三种注入方式**：① 构造器注入（推荐，不可变且便于单元测试）② setter 注入（灵活但对象可能不完整）③ 字段注入（@Autowired 字段，简单但降低可测试性，不推荐复杂项目）。
- **原理**：Spring 创建 Bean 时解析依赖关系图，按需实例化并注入，基于反射和 JavaBean 规范，支持循环依赖（三级缓存）。
- **例子**：@Component 标记组件、@Autowired 标记注入点，Spring 启动时自动装配，如 SqlSessionFactory、RedisTemplate 都是 DI 管理的典型。
- **本质**：把对象创建和组装责任从应用代码转移到容器。

## 4. 什么是 AOP？

分类：Spring
难度：中等
标签：Spring, AOP, 切面
关键词：横切关注点, 切点, 通知, 切面

### 简短回答
AOP 面向切面编程，把日志、权限、事务等横切逻辑抽出来统一织入目标方法，解决代码重复和集中管理问题。

### 详细回答
- **概念**：切点（Pointcut）决定拦截哪些方法；通知（Advice）定义在何时执行（前置/后置/环绕）；切面（Aspect）是切点和通知的组合。
- **实现**：依赖动态代理，有接口用 JDK 动态代理，没接口用 CGLIB；通过 @Around 等注解即可织入。
- **典型场景**：Controller 层统一打日志、Service 方法加 @Transactional。
- **注意**：业务逻辑本身不该塞进切面，否则流程难懂；AOP 是工具不是魔法，别滥用。

## 5. Spring AOP 默认用的是什么动态代理，两者的区别？

分类：Spring
难度：中等
标签：Spring AOP, 动态代理
关键词：JDK 动态代理, CGLIB, InvocationHandler

### 简短回答
目标类实现了接口就用 JDK 动态代理，没实现接口用 CGLIB；JDK 代理基于接口、CGLIB 基于继承。

### 详细回答
- **JDK 动态代理**：Java 原生，核心是 Proxy + InvocationHandler，要求必须有接口，生成的代理对象是接口实现类实例，不依赖第三方库。
- **CGLIB**：基于 ASM 字节码框架，通过继承创建子类增强，目标类不能是 final、方法不能是 final/private；没接口也能代理，但多一层继承、启动时生成 class 稍耗内存。
- **选择逻辑**：Spring 根据目标类是否实现接口自动选择；可强制用 CGLIB（@EnableAspectJAutoProxy(proxyTargetClass = true)）。
- **应用**：Spring Boot 自动配置、事务管理底层都可能混用两种方式。

## 6. 什么是循环依赖（常问）？

分类：Spring
难度：中等
标签：Spring, 循环依赖
关键词：三级缓存, 提前暴露

### 简短回答
循环依赖是多个 Bean 互相依赖形成闭环（如 A 依赖 B、B 依赖 A）；Spring 靠三级缓存提前暴露"半成品"实例解决部分场景。

### 详细回答
- **三级缓存**：一级 singletonObjects 存完全初始化的单例；二级 earlySingletonObjects 存提前暴露的原始对象；三级 singletonFactories 存生成早期对象的工厂函数。
- **解决范围**：只有单例 Bean 且通过 setter/字段注入才能自动解环；构造器注入的循环依赖直接抛异常。
- **原型 Bean**：不走缓存，每次新建，循环依赖直接报错。
- **建议**：警惕隐式耦合，必要时用 @Lazy 推迟加载。

## 7. Spring 如何解决循环依赖？

分类：Spring
难度：困难
标签：Spring, 循环依赖, 三级缓存
关键词：singletonFactories, 提前暴露, 半成品

### 简短回答
通过三级缓存和提前暴露对象引用，把实例化和初始化分开：创建 A 时先暴露半成品 A，B 拿到它完成初始化，再回头完成 A 的属性填充。

### 详细回答
- **流程**：① 创建 A 时 new 出实例就放入 singletonFactories，工厂能返回未完全初始化的 A；② 创建 B 发现需要 A，从 singletonFactories 拿到"半成品"A，B 完成注入进一级缓存；③ 回到 A 的初始化，从一级缓存拿完整 B，完成 A 的属性填充和初始化。
- **三级缓存分工**：一级放初始化好的 Bean，二级放提前暴露的原始对象，三级放 ObjectFactory 生成早期引用。
- **限制**：只解决单例作用域下的 setter 注入循环依赖；构造器注入和 prototype 作用域不支持。
- **代码**：用 @Autowired 注入即可，框架自动处理。

## 8. 为什么 Spring 循环依赖需要三级缓存，二级不够吗？

分类：Spring
难度：困难
标签：Spring, 循环依赖, 三级缓存
关键词：ObjectFactory, 代理对象, AOP

### 简短回答
三级缓存是为了拿到正确的代理对象：涉及 AOP 时，B 需要的是 A 的代理而非原始对象，三级缓存通过 ObjectFactory 延迟生成代理。

### 详细回答
- **场景**：两个 Bean 都涉及 AOP（如都加 @Transactional），相互注入时必须是代理对象。
- **假设只有二级缓存**：A 创建时把原始实例放二级缓存，B 拿到的就是原始对象，后续 A 再代理，B 拿到的是错的，不经过代理逻辑。
- **三级缓存的价值**：A 创建时把自己包装成 ObjectFactory 放三级缓存；B 需要 A 时触发 getEarlyBeanReference，拿到经过 BeanPostProcessor 处理后的正确代理对象。
- **最终**：A 创建完升级到一级缓存，保证一致性。
- **核心**：延迟代理对象生成时机，确保中间环节拿到正确增强过的早期引用。

## 9. 说下 Spring Bean 的生命周期？

分类：Spring
难度：中等
标签：Spring, Bean 生命周期
关键词：实例化, 属性填充, BeanPostProcessor, 初始化

### 简短回答
Bean 生命周期从实例化、属性填充、初始化前/后处理、放入单例池到销毁，容器全程管理，可在关键节点插入自定义逻辑。

### 详细回答
- **实例化**：反射调用构造方法创建对象，尚未注入属性。
- **属性填充**：依赖字段通过 setter/自动注入赋值。
- **初始化前处理**：BeanPostProcessor 的 postProcessBeforeInitialization 执行，AOP 代理可能在这生成。
- **初始化**：先调 InitializingBean 的 afterPropertiesSet，再执行 init-method。
- **初始化后处理**：postProcessAfterInitialization 再介入，很多代理逻辑（如事务代理）在这完成。
- **放入单例池**：单例默认放进 singletonObjects。
- **销毁**：容器关闭时调 DisposableBean 的 destroy 和 destroy-method。
- **注意**：prototype Bean 容器不负责销毁；两个 BeanPostProcessor 扩展点是 Spring 功能的织入点。

## 10. Spring MVC 具体的工作原理？

分类：Spring
难度：中等
标签：Spring MVC, DispatcherServlet
关键词：HandlerMapping, HandlerAdapter, ViewResolver

### 简短回答
Spring MVC 围绕 DispatcherServlet 前端控制器展开，请求经 HandlerMapping 找控制器、HandlerAdapter 调用方法、ViewResolver 解析视图、最后渲染响应。

### 详细回答
- **HandlerMapping**：根据 URL 找对应 Controller 方法，如 RequestMappingHandlerMapping 基于注解扫描路由。
- **HandlerAdapter**：真正调用 @RequestMapping 标记的方法，不同处理器类型用不同适配器。
- **ModelAndView / 响应数据**：方法执行完得到 ModelAndView 或响应数据，ViewResolver 解析视图名。
- **渲染输出**：REST API 直接用 @ResponseBody，数据经 Jackson 序列化成 JSON，不经过视图渲染。
- **拦截器**：Interceptor 前后穿插，适合日志、权限校验。
- **本质**：Spring Boot 自动配置搭好这些组件，写个 @RestController 就能跑，背后是这套机制。

## 11. 你了解的 Spring 都用到哪些设计模式？

分类：Spring
难度：中等
标签：Spring, 设计模式
关键词：单例, 工厂, 代理, 模板方法, 观察者

### 简短回答
Spring 用了单例、工厂、代理、模板方法、观察者等设计模式，且是为解决实际问题而非套模式。

### 详细回答
- **单例模式**：默认 Bean 作用域就是单例，容器启动创建一次、后续复用。
- **工厂模式**：BeanFactory 和 ApplicationContext 负责实例化、配置、组装 Bean。
- **代理模式**：AOP 的基础，JDK 动态代理（有接口）或 CGLIB（无接口），事务 @Transactional 前后织入开启/提交逻辑。
- **模板方法模式**：JdbcTemplate 固定"获取连接-执行 SQL-处理结果集"流程，变化部分（结果映射）留给 RowMapper。
- **观察者模式**：Spring 事件机制，发布 ApplicationEvent，监听器 @EventListener 接收。
- **组合使用**：AOP + 事务 + 代理形成声明式事务解决方案。

## 12. Spring 有哪几种事务传播行为？

分类：Spring
难度：中等
标签：Spring, 事务传播
关键词：REQUIRED, REQUIRES_NEW, NESTED

### 简短回答
共七种，最常用 REQUIRED（默认，有事务加入没则新建）和 REQUIRES_NEW（挂起当前新建独立事务）。

### 详细回答
- **REQUIRED**：当前没事务就新建，有就用已有的，默认行为。
- **REQUIRES_NEW**：新建全新事务并挂起当前，适合独立提交（记日志、发通知，不能因主业务回滚跟着回滚）。
- **SUPPORTS**：有事务加入，没有也正常，适合查询。
- **NOT_SUPPORTED**：总以非事务执行，如调第三方接口不想卷入事务。
- **MANDATORY**：必须在事务里运行，没有抛异常。
- **NEVER**：绝对不能有事务，有就抛异常。
- **NESTED**：嵌套事务，基于 Savepoint，自己回滚不影响外层，但外层回滚它也回滚，注意数据库支持情况。
- **关键**：理解每个行为适用的业务场景，而非死记名字。

## 13. 说说 Spring 启动过程？

分类：Spring
难度：困难
标签：Spring, 启动流程
关键词：refresh, BeanFactory, 事件发布

### 简短回答
Spring 启动核心是 IoC 容器初始化和刷新，入口在 refresh() 方法，约 12 个步骤，关键是 BeanFactory 准备、扩展注册、bean 实例化、事件发布四阶段。

### 详细回答
- **准备环境**：设置环境变量、系统属性，校验必要配置。
- **创建 BeanFactory**：读取 <bean> 定义或 @Component 注解类，注册元信息（此时不实例化）。
- **加载扩展点**：注册 BeanPostProcessor 和 ApplicationListener，AOP 在此织入代理。
- **实例化单例**：finishBeanFactoryInitialization 遍历非懒加载单例，触发构造、依赖注入、初始化（@PostConstruct），循环依赖靠三级缓存解决。
- **发布事件**：发布 ContextRefreshedEvent，嵌入式 Tomcat 也在这时启动对外服务。
- **入口**：AbstractApplicationContext 的 refresh() 方法，如果 bean 初始化失败（如数据库连不上），启动直接卡住。

## 14. Spring 中事务失效的常见场景有哪些？

分类：Spring
难度：中等
标签：Spring, 事务, 事务失效, AOP
关键词：@Transactional, 同类调用, 异常捕获, 代理

### 简短回答
常见场景包括方法没有经过 Spring 代理、同类内部调用绕过代理、异常被捕获后没有继续抛出、方法可见性或事务配置不符合要求，以及数据库引擎不支持事务。

### 详细回答
1. **同类内部调用**：类中的方法 A 直接调用同类方法 B，即使 B 标注了 `@Transactional`，调用也没有经过代理对象，事务增强不会生效。
2. **对象不是 Spring Bean**：通过 `new` 创建的对象不受 Spring 容器管理，其事务注解不会被代理处理。
3. **异常被吞掉**：事务方法捕获异常后不再抛出，事务拦截器无法感知失败，默认不会回滚。
4. **回滚规则不匹配**：默认通常只对运行时异常和错误回滚，受检异常需要通过 `rollbackFor` 明确配置。
5. **数据库不支持事务**：例如使用不支持事务的存储引擎时，Spring 的事务边界无法改变数据库本身的能力。
- **排查方法**：先确认调用链是否经过代理，再检查异常类型、传播行为、事务管理器和数据库连接是否属于同一个事务。
