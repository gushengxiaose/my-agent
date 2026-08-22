# Java 基础面试题

> 说明：本文件收录 Java 语言基础相关题目，涵盖基本数据类型、包装类、equals、String、异常、final、重载重写、抽象类与接口、泛型、反射、数据结构与 I/O 等高频考点。

## 1. 数组和链表在 Java 中的区别是什么？

分类：Java 基础
难度：简单
标签：数组, 链表, ArrayList, LinkedList
关键词：连续内存, 随机访问, 指针, O(1), O(n)

### 简短回答
数组是一块连续的内存空间，支持随机访问；链表由分散的节点通过指针连接，增删快但查找慢。在 Java 中分别对应 ArrayList 与 LinkedList 的底层实现。

### 详细回答
- **内存布局**：数组在堆里申请一块连续内存，大小初始化时就固定；链表每个节点分散在堆里，靠 next 指针连接，增删只需改指针。
- **访问效率**：数组支持随机访问，`get(i)` 是 O(1)，通过 `base + offset` 直接定位；链表必须从头遍历，最坏 O(n)。
- **插入删除**：数组中间插入需搬移后续元素，代价 O(n)；链表定位后改前后指针即可，O(1) 搞定，所以 LinkedList 更适合频繁增删。
- **空间开销**：数组只存数据、内存紧凑；链表每个节点还需多存 next/prev 引用，空间利用率低。
- **Java 映射**：ArrayList 底层是数组，LinkedList 底层是双向链表。

## 2. 说说你知道的几种 I/O 模型

分类：Java 基础
难度：中等
标签：IO, NIO, 多路复用, epoll
关键词：阻塞 IO, 非阻塞 IO, select, poll, epoll, 异步 IO

### 简短回答
Unix/Linux 下主要有五种 I/O 模型：阻塞 I/O、非阻塞 I/O、I/O 多路复用、信号驱动 I/O 和异步 I/O，区别在于数据在内核态与用户态之间搬移的方式不同。

### 详细回答
- **阻塞 I/O**：调用 `read` 时线程一直卡住，直到数据从网卡到达并拷贝到用户缓冲区；实现简单但并发能力差。
- **非阻塞 I/O**：把 socket 设为 NONBLOCK，每次 read 立即返回，没数据就报 EAGAIN；需要轮询，CPU 空转严重，实际很少直接用。
- **I/O 多路复用**：select、poll、epoll 都属于这类，一个线程监听多个 socket 的事件；epoll 通过注册 fd 和事件回调，Nginx、Redis、Netty 都靠它扛住高并发。
- **信号驱动 I/O**：内核收到数据后发 SIGIO 信号通知应用；信号处理复杂，用得少。
- **异步 I/O**：如 POSIX 的 aio_read、Linux 的 io_uring，发起读请求后立即返回，数据由内核准备好并拷贝完再回调；编程模型复杂，Java AIO 落地不多。
- **主流选择**：高性能服务基本都选 epoll 这条路，资源利用率最高。

## 3. Java 中的八种基本数据类型分别是什么？它们的包装类有哪些？

分类：Java 基础
难度：简单
标签：基本数据类型, 包装类
关键词：byte, short, int, long, float, double, char, boolean

### 简短回答
八种基本类型是 byte、short、int、long、float、double、char、boolean，对应的包装类分别是 Byte、Short、Integer、Long、Float、Double、Character、Boolean。

### 详细回答
- **整数型**：byte（1 字节）、short（2 字节）、int（4 字节，默认）、long（8 字节，字面量加 L）。
- **浮点型**：float（4 字节，加 F）、double（8 字节，默认）。
- **字符型**：char（2 字节，存 Unicode 字符）。
- **布尔型**：boolean（只有 true/false）。
- **包装类**：每种基本类型都有对应引用类型包装类，提供自动装箱/拆箱；Integer 对 -128~127 有缓存。
- **用途**：集合和泛型只支持对象，需要包装类；包装类还提供了 `parseXxx`、`valueOf` 等工具方法。

## 4. == 和 equals() 的区别是什么？

分类：Java 基础
难度：简单
标签：equals, 比较
关键词：引用比较, 值比较, 重写 equals

### 简短回答
== 比较基本类型的值或引用类型的地址；equals() 默认也是比较引用地址，但可被重写来比较对象内容。

### 详细回答
- **基本类型**：== 直接比较值是否相等。
- **引用类型**：== 比较两个引用是否指向同一个对象（地址是否相同）。
- **equals()**：Object 的默认实现就是 `==`，比较引用；String、Integer 等重写了 equals 来比较内容。
- **注意**：重写 equals 必须同时重写 hashCode，否则对象放入 HashMap/HashSet 时会出现"相等但哈希不同"导致无法正确查找的问题。

## 5. String、StringBuilder、StringBuffer 的区别是什么？

分类：Java 基础
难度：简单
标签：String, StringBuilder, StringBuffer
关键词：不可变, 可变, 线程安全

### 简短回答
String 不可变；StringBuilder 可变且非线程安全；StringBuffer 可变且线程安全（方法加 synchronized）。

### 详细回答
- **String**：不可变，底层是 final 的 byte[]，每次拼接都创建新对象，频繁拼接性能差，但可被常量池复用、天然线程安全。
- **StringBuilder**：可变，非线程安全，单线程高频拼接性能最好，是首选。
- **StringBuffer**：可变，方法用 synchronized 修饰，线程安全但性能略低。
- **场景**：少量拼接或需要常量池用 String；单线程大量拼接用 StringBuilder；多线程共享拼接用 StringBuffer。

## 6. Java 中的异常处理机制是怎样的？checked 异常和 unchecked 异常的区别？

分类：Java 基础
难度：中等
标签：异常, checked, unchecked
关键词：Throwable, RuntimeException, try-catch-finally

### 简短回答
Java 通过 Throwable 体系处理异常，用 try-catch-finally 捕获处理；checked 异常编译期强制处理，unchecked 异常不强制。

### 详细回答
- **体系**：Throwable 下分 Error（系统级错误，不可处理）和 Exception；Exception 又分 checked 和 unchecked。
- **checked 异常**：Exception 的子类（除 RuntimeException），如 IOException、SQLException，编译期强制 try-catch 或 throws 声明。
- **unchecked 异常**：RuntimeException 及其子类，如 NullPointerException、IndexOutOfBoundsException，编译期不强制处理。
- **处理方式**：try-catch-finally、throws 声明、throw 抛出；finally 一定执行（除 System.exit）；try-with-resources 可自动关闭资源。

## 7. Java 中的 final、finally、finalize 分别有什么作用？

分类：Java 基础
难度：简单
标签：final, finally, finalize
关键词：不可变, 资源释放, 对象回收

### 简短回答
final 修饰类/方法/变量表示不可继承、不可重写、不可修改；finally 是异常处理中一定执行的代码块；finalize 是对象回收前调用的方法（已废弃）。

### 详细回答
- **final**：修饰类不可被继承、方法不可被重写、变量（基本类型值或引用指向）不可变，常用于常量、不可变类。
- **finally**：try 语句后一定执行的代码块，用于释放资源（关闭连接、流）；即使方法 return 或抛异常也会执行。
- **finalize**：Object 定义的方法，在 GC 回收对象前被调用，JDK 9 已废弃，因为执行时机不确定、可能导致对象复活；应改用 try-with-resources 或显式清理。

## 8. Java 中的重载和重写有什么区别？

分类：Java 基础
难度：简单
标签：重载, 重写
关键词：方法签名, 编译期多态, 运行时多态

### 简短回答
重载是同类中方法名相同、参数列表不同（编译期多态）；重写是子类覆盖父类同签名方法（运行时多态）。

### 详细回答
- **重载**：方法名相同、参数个数/类型/顺序不同，与返回值类型无关；编译期根据参数确定调用哪个，属于编译期多态。
- **重写**：子类方法与父类方法签名一致，返回类型可为子类型（协变返回），访问权限不能更小、抛出异常不能更宽；运行时动态分派，属于运行时多态。
- **细节**：重写建议加 @Override 注解让编译器校验；构造方法不能被重写但能被重载；static 方法不能被重写（可被隐藏）。

## 9. Java 中的抽象类和接口有什么区别？什么时候使用抽象类，什么时候使用接口？

分类：Java 基础
难度：中等
标签：抽象类, 接口
关键词：单继承, 多实现, is-a, can-do

### 简短回答
抽象类是"is-a"关系，单继承、可有构造器和成员变量；接口是"can-do"契约，可多实现，Java 8 后支持 default/static 方法。

### 详细回答
- **抽象类**：单继承，可有构造方法、成员变量、具体方法和抽象方法，用于抽取公共属性和行为。
- **接口**：可多实现，字段默认 public static final，方法默认 public abstract；Java 8 加入 default/static 方法，Java 9 支持私有方法。
- **使用场景**：需要共享代码或状态、表达"是什么"关系时用抽象类；只定义能力契约、需要多实现时用接口。
- **语义**：抽象类强调"是什么"（is-a），接口强调"能做什么"（can-do）。

## 10. Java 中的泛型是什么？泛型擦除是怎么回事？

分类：Java 基础
难度：中等
标签：泛型, 类型擦除
关键词：类型参数, 编译期检查, 桥方法

### 简短回答
泛型提供编译期类型安全检查、避免强转；类型擦除指编译后泛型类型信息被擦除，替换为边界类型或 Object。

### 详细回答
- **作用**：编译期类型检查，避免运行时 ClassCastException，让集合等容器更安全，如 List<String> 只能加 String。
- **类型擦除**：编译后泛型信息被擦除，List<String> 和 List<Integer> 在运行时都是 List，替换为边界类型或 Object，因此运行时无法区分、不能重载仅泛型不同的方法。
- **桥方法**：为保证多态，编译器为泛型类生成桥方法。
- **通配符**：`?` 无限定、`? extends T`（上界，读）、`? super T`（下界，写）。

## 11. Java 中的反射机制是什么？有什么应用场景？

分类：Java 基础
难度：中等
标签：反射
关键词：Class, 运行时, 动态代理

### 简短回答
反射在运行时动态获取类的结构信息（构造器、方法、字段）并操作对象，是框架实现的核心能力。

### 详细回答
- **核心入口**：Class 对象，通过 `Class.forName`、`obj.getClass()`、`类名.class` 获取，进而拿到构造器、方法、字段。
- **能力**：运行时创建对象、调用方法、访问和修改字段（含私有字段，需 setAccessible）。
- **应用场景**：Spring IOC（实例化 Bean、依赖注入）、动态代理、MyBatis 结果映射、注解处理、序列化框架等都依赖反射。
- **缺点**：性能开销较大、破坏封装性、绕过编译期类型检查；能不用就不用，框架内部使用为主。
