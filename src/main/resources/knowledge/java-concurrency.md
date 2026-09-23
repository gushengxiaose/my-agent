# Java 并发面试题

## 1. Java 中如何创建多线程？

分类：Java 并发
难度：简单
标签：多线程, Thread, Runnable
关键词：Thread, Runnable, Callable, FutureTask, 线程池

### 简短回答
常用方式有继承 Thread 类、实现 Runnable 接口、用 Callable + FutureTask 拿返回值；实际开发中基本都用线程池创建。

### 详细回答
- **继承 Thread**：直接 new Thread 重写 run 方法，简单但不推荐，因为 Java 不支持多继承。
- **实现 Runnable**：任务与线程解耦，任务类可交给 Thread 或线程池，更灵活。
- **Callable + FutureTask**：需要返回值、能抛异常时用，配合 FutureTask 拿结果，`future.get()` 阻塞等待。
- **实际开发**：几乎不手动 new Thread，用 Executors/ThreadPoolExecutor 复用线程、控制资源，避免频繁创建线程搞崩系统。

## 2. 线程和进程有什么区别？

分类：Java 并发
难度：简单
标签：进程, 线程, 上下文切换
关键词：资源分配, CPU 调度, 栈, 堆内存

### 简短回答
进程是资源分配的基本单位，线程是 CPU 调度的基本单位；一个进程可含多个线程，线程共享进程内存但各有独立的栈和程序计数器。

### 详细回答
- **隔离性**：进程间相互隔离，一个进程崩溃通常不影响另一个；线程共享所属进程的堆内存，需注意数据竞争。
- **创建开销**：进程要分配独立地址空间、做页表映射，创建开销大；线程创建（pthread_create）代价小得多。
- **切换成本**：进程切换要换整个地址空间映射，线程切换只刷新少量寄存器，成本更低。
- **适用场景**：高并发用多线程（如 Tomcat 线程池）；隔离性要求高的场合用多进程（如浏览器标签页独立进程）。

## 3. 线程的生命周期在 Java 中是如何定义的？

分类：Java 并发
难度：简单
标签：线程, 生命周期
关键词：NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED

### 简短回答
Java 线程生命周期由 Thread.State 枚举定义，共 6 种状态：新建、可运行、阻塞、等待、限期等待、终止。

### 详细回答
- **新建（NEW）**：线程对象已创建但还没调 start()。
- **可运行（RUNNABLE）**：调 start() 后进入，可能正在运行也可能等待 CPU 调度，JVM 不区分就绪与运行。
- **阻塞（BLOCKED）**：试图获取被其他线程持有的 synchronized 锁，直到锁释放。
- **等待（WAITING）**：调 wait()、join() 或 LockSupport.park()，无限期等待直到被显式唤醒。
- **限期等待（TIMED_WAITING）**：调 sleep(long)、wait(long)、join(long) 等带超时的方法。
- **终止（TERMINATED）**：任务执行完毕或抛出未捕获异常，线程不可复用。

## 4. 你了解 Java 线程池的原理吗？

分类：Java 并发
难度：中等
标签：线程池, ThreadPoolExecutor
关键词：核心线程, 阻塞队列, 拒绝策略

### 简短回答
线程池用少量线程处理大量任务，通过阻塞队列暂存任务，核心线程常驻、非核心线程空闲回收，避免频繁创建销毁线程的开销。

### 详细回答
- **工作流程**：① 当前线程数小于核心线程数 → 直接建新线程执行；② 达到核心线程数 → 任务入队；③ 队列满且小于最大线程数 → 建临时线程；④ 队列满且达到最大值 → 触发拒绝策略（默认抛异常）。
- **常见类型**：FixedThreadPool 固定线程 + 无界队列（易 OOM）；CachedThreadPool 无限线程；ScheduledThreadPool 支持定时周期任务。
- **实践**：Dubbo、Tomcat 都自定义了线程池策略；自己用一定要显式构造 ThreadPoolExecutor，别直接用 Executors 工厂方法。

## 5. 如何合理地设置 Java 线程池的线程数？

分类：Java 并发
难度：中等
标签：线程池, 参数调优
关键词：CPU 密集, IO 密集, 核心数

### 简短回答
CPU 密集型设为核心数 + 1，IO 密集型设为核心数 × 2 或按"等待时间/工作时间"公式计算，避免线程过多导致上下文切换。

### 详细回答
- **CPU 密集型**：线程太多反而因上下文切换拖慢性能，一般设 CPU 核心数 + 1，用 `Runtime.getRuntime().availableProcessors()` 获取核心数。
- **IO 密集型**：线程常等待 IO，CPU 空闲，需开更多线程压榨 CPU，公式为 `核心数 × (1 + 等待时间/工作时间)`，经验值为核心数 × 2 或更高。
- **混合型**：建议拆分，用不同线程池隔离（如 ForkJoinPool 处理并行计算，自定义线程池跑 HTTP 调用）。
- **注意**：别用 Executors 工厂方法（无界队列易 OOM），用 ThreadPoolExecutor 手动传参。

## 6. Java 线程池有哪些拒绝策略？

分类：Java 并发
难度：中等
标签：线程池, 拒绝策略
关键词：AbortPolicy, CallerRunsPolicy, DiscardOldestPolicy, DiscardPolicy

### 简短回答
JDK 内置四种拒绝策略：AbortPolicy 抛异常、CallerRunsPolicy 由提交线程执行、DiscardOldestPolicy 丢弃最老任务、DiscardPolicy 静默丢弃。

### 详细回答
- **AbortPolicy**：饱和后新任务立刻抛 RejectedExecutionException，适合不能丢任务的场景（如核心交易下单）。
- **CallerRunsPolicy**：让提交任务的线程自己执行，能减缓提交速度，常用于负载较高的服务端。
- **DiscardOldestPolicy**：丢弃队列里最老的任务腾位置，适合实时性要求高、老任务不如新任务重要的场景。
- **DiscardPolicy**：静默丢弃，适合允许丢失的场景（如日志上报、埋点数据）。
- **自定义**：实现 RejectedExecutionHandler 接口，如记日志、写死信队列，防止任务彻底丢失。

## 7. 你使用过哪些 Java 并发工具类？

分类：Java 并发
难度：中等
标签：并发工具类, JUC
关键词：Semaphore, CountDownLatch, CyclicBarrier, ReentrantReadWriteLock

### 简短回答
常用 JUC 工具类有 ThreadPoolExecutor、ReentrantReadWriteLock、Semaphore、CountDownLatch、CyclicBarrier、ConcurrentHashMap 等。

### 详细回答
- **ThreadPoolExecutor**：批量任务用自定义线程池，IO 密集设为 2 × CPU 数，拒绝策略选 CallerRunsPolicy 防雪崩。
- **ReentrantReadWriteLock**：读多写少场景多个读线程并发、写独占，性能比 synchronized 高。
- **Semaphore**：做限流，如第三方接口 QPS 上限 100，初始化 permit=100，请求前 acquire、结束后 release。
- **CountDownLatch**：一等多，主线程等 3 个加载任务完成再启动服务。
- **CyclicBarrier**：多等一，所有线程到齐才继续，如并发压测统一发压。
- **ConcurrentHashMap**：缓存计数、共享状态存储，1.8 用 CAS + synchronized，冲突少、吞吐高。

## 8. Synchronized 和 ReentrantLock 有什么区别？

分类：Java 并发
难度：中等
标签：锁, synchronized, ReentrantLock
关键词：可中断, 公平锁, Condition

### 简短回答
synchronized 是 JVM 层面的自动加解锁，ReentrantLock 是 API 级别需手动 lock/unlock；后者支持可中断、公平锁和 Condition 条件等待。

### 详细回答
- **实现层面**：synchronized 自动加锁、退出自动释放（异常也不死锁）；ReentrantLock 需手动 lock()/unlock()，通常配合 try-finally。
- **等待可中断**：ReentrantLock 能响应中断，避免无限等待；synchronized 只能傻等。
- **公平锁**：ReentrantLock 可指定公平模式按排队顺序获取；synchronized 始终非公平。
- **条件等待**：ReentrantLock 配合 Condition 实现更灵活的线程通信；synchronized 只能靠 wait/notify。
- **性能**：synchronized 加了偏向锁/轻量级锁优化后，多数场景与 ReentrantLock 相当甚至更好。
- **选择**：一般优先 synchronized；需要超时、可中断、公平锁时才用 ReentrantLock。

## 9. 如何优化 Java 中的锁的使用？

分类：Java 并发
难度：中等
标签：锁优化, CAS, 读写锁
关键词：无锁, 锁粒度, StampedLock

### 简短回答
优化锁的关键是减少争用、降低开销：能无锁就无锁、缩小锁粒度、替换重锁、读多写少用读写锁。

### 详细回答
- **无锁结构**：计数用 AtomicInteger、状态切换用 AtomicReference，底层 CAS 实现，比 synchronized 轻太多。
- **缩小锁粒度**：如 ConcurrentHashMap 按桶加锁，读写不同桶互不干扰；也可按用户 ID 取模分片加锁。
- **替换重锁**：synchronized 竞争激烈会膨胀成重量级锁，此时 ReentrantLock 更灵活（公平、可中断、超时、Condition）。
- **读写锁**：ReentrantReadWriteLock 允许多读并发、写独占，但注意"写饥饿"；JDK 8 的 StampedLock 支持乐观读，性能更好但更复杂。
- **注意**：finally 里 unlock，漏了会死锁。

## 10. 说说 AQS 吧？

分类：Java 并发
难度：困难
标签：AQS, 同步器
关键词：AbstractQueuedSynchronizer, state, CLH 队列

### 简短回答
AQS 是 Java 并发包构建锁和同步器的底层基础，用 volatile int state 表示同步状态，通过 CAS 修改，失败线程进 CLH 队列等待。

### 详细回答
- **核心**：volatile 的 int state 表示同步状态（加锁次数、信号量许可数），线程通过 CAS 修改 state，成功拿资源、失败入队。
- **等待队列**：双向链表（CLH 队列），每个节点代表一个线程；没抢到锁的线程包装成 Node 入队挂起，前驱释放后唤醒后继，实现公平调度。
- **模板方法**：把获取/释放逻辑留给子类实现（tryAcquire、tryRelease），自己只管排队和阻塞，如 ReentrantLock、Semaphore、CountDownLatch 都基于它。
- **模式**：独占模式（ReentrantLock）、共享模式（Semaphore），支持公平/非公平策略。
- **注意**：简单计数或一次性事件直接用 JDK 现成工具，不必重复造轮子。

## 11. 什么是 Java 的 CAS（Compare-And-Swap）操作？

分类：Java 并发
难度：中等
标签：CAS, 原子操作
关键词：compareAndSwap, Unsafe, ABA, 自旋

### 简短回答
CAS 是 CPU 指令支持的原子操作，包含内存位置 V、预期旧值 A、新值 B，仅当 V 当前值等于 A 时才更新为 B，整个过程原子不可打断。

### 详细回答
- **实现**：底层是 CPU 的 cmpxchg 指令，Java 的 Unsafe 类封装，AtomicInteger/AtomicLong 基于它实现，`incrementAndGet()` 就是不断 CAS 加 1 直到成功。
- **优点**：避免传统锁的阻塞问题，适合多读少写、竞争不激烈的场景。
- **ABA 问题**：值从 A→B→A，CAS 误判没变过，用 AtomicStampedReference 带版本号解决。
- **自旋开销**：冲突频繁时线程一直重试，CPU 可能飙高。
- **限制**：只能保证单个变量原子性，多变量得上锁或用 synchronized。
- **应用**：ConcurrentHashMap、AQS 等组件底层大量依赖 CAS。

## 12. Java 中 volatile 关键字的作用是什么？

分类：Java 并发
难度：中等
标签：volatile, 可见性, 指令重排
关键词：内存屏障, 主内存, 原子性

### 简短回答
volatile 保证变量的可见性和禁止指令重排序，但不保证原子性；适用于状态标志位和一次性安全发布。

### 详细回答
- **可见性**：每次读 volatile 变量直接从主内存加载，每次写立刻刷新回主内存，绕开线程工作内存，使修改对其他线程立即可见。
- **有序性**：通过内存屏障，禁止 volatile 写与前面的读写重排序、volatile 读与后面的读写重排。
- **不保证原子性**：如 i++ 复合操作即使变量是 volatile 仍可能出错，需用 synchronized 或 AtomicInteger。
- **典型场景**：标志位控制循环（volatile boolean running），Double-Checked Locking 中单例引用必须加 volatile。
- **注意**：别当 synchronized 用，搞不定复杂同步逻辑。

## 13. Java 中什么情况会导致死锁？如何避免？

分类：Java 并发
难度：中等
标签：死锁, 锁顺序
关键词：互斥, 占有并等待, 循环等待, tryLock

### 简短回答
死锁是多个线程循环等待对方持有的锁；需同时满足互斥、占有并等待、不可抢占、循环等待四个条件，打破任意一个即可避免。

### 详细回答
- **四个条件**：① 互斥（锁排他）② 占有并等待（拿着锁还等另一把）③ 不可抢占（不能强行拿走）④ 循环等待（A 等 B、B 等 A）。
- **统一加锁顺序**：约定先申请 ID 小的锁再申请大的，避免反向依赖。
- **tryLock 带超时**：最多等 5 秒，拿不到就释放已有资源退回来重试，而不是死磕。
- **常见场景**：数据库行锁、Redis 分布式锁、Spring 事务嵌套调用加锁顺序乱都可能中招。
- **核心**：设计阶段想清楚资源依赖关系，别让锁的获取路径打结。

## 14. 为什么 Java 中的 ThreadLocal 对 key 的引用为弱引用？

分类：Java 并发
难度：中等
标签：ThreadLocal, 弱引用, 内存泄漏
关键词：ThreadLocalMap, 弱引用, remove

### 简短回答
ThreadLocal 的 key 是弱引用是为了防止 ThreadLocal 实例本身泄漏；外部没有强引用时下一次 GC 就能回收 key，但 value 仍需手动 remove()。

### 详细回答
- **背景**：每个线程的 ThreadLocalMap，key 是 ThreadLocal 实例、value 是线程本地值；若用强引用，即使外部置 null，线程存活时 key 仍被访问，GC 无法回收，造成泄漏。
- **弱引用的作用**：外部无强引用时，GC 能回收 key，此时 key 变 null，value 成为"脏 entry"。
- **局限**：value 不会被自动清理，仍会累积，必须显式调用 remove()（尤其 Tomcat 复用线程池场景）。
- **最佳实践**：每次用完都 remove()，弱引用只是减轻泄漏风险，真正的安全靠主动清理。

## 15. Java 的 synchronized 是怎么实现的？

分类：Java 并发
难度：困难
标签：synchronized, 锁升级
关键词：monitor, 偏向锁, 轻量级锁, 重量级锁, Mark Word

### 简短回答
synchronized 依赖 JVM 的 monitor 支持，底层是 ObjectMonitor；锁状态存对象头 Mark Word，随竞争情况从偏向锁→轻量级锁→重量级锁升级。

### 详细回答
- **monitor**：每个对象关联一个 monitor（HotSpot 用 C++ 的 ObjectMonitor），线程进入 synchronized 块需先获取其所有权。
- **锁升级**：① 无竞争用偏向锁，记录线程 ID，同线程再进直接通过；② 竞争不激烈升级轻量级锁，CAS 把 Mark Word 换成指向栈中锁记录的指针；③ 竞争激烈膨胀为重量级锁，线程进入阻塞态由 OS 调度。
- **Mark Word**：64 位下占 8 字节，存哈希码、分代年龄、锁标志位等。
- **字节码**：synchronized 块生成 monitorenter/monitorexit 指令，对应 ObjectMonitor 的 enter()/exit()。
- **本质**：JVM 自动管理的"内置锁"，解锁时释放 monitor 并唤醒等待线程。

## 16. 线程池的核心参数有哪些？工作流程是怎样的？

分类：Java 并发
难度：中等
标签：线程池, 并发, 核心参数, 工作流程
关键词：线程池, corePoolSize, maximumPoolSize, 拒绝策略, BlockingQueue

### 简短回答
核心参数包括核心线程数、最大线程数、空闲存活时间、阻塞队列、线程工厂和拒绝策略。提交任务时会先创建核心线程，核心线程满后进入队列，队列满后创建非核心线程，达到最大线程数后执行拒绝策略。

### 详细回答
- **核心参数**：`corePoolSize`（核心线程数）、`maximumPoolSize`（最大线程数）、`keepAliveTime`（空闲存活时间）、`unit`（时间单位）、`workQueue`（阻塞队列）、`threadFactory`（线程工厂）和 `handler`（拒绝策略）。
- **工作流程**：
  1. 提交任务时，如果当前线程数小于核心线程数，创建核心线程执行任务。
  2. 核心线程已满时，将任务放入阻塞队列。
  3. 阻塞队列已满且当前线程数小于最大线程数时，创建非核心线程执行任务。
  4. 线程数达到最大值后，执行拒绝策略。
- **实践注意**：线程池参数应结合任务类型、CPU 核数、队列容量和压测结果设置，不能只套用固定数字。

## 17. ThreadLocal 的实现原理？为什么会导致内存泄漏？

分类：Java 并发
难度：困难
标签：ThreadLocal, 内存泄漏, 并发, 弱引用
关键词：ThreadLocal, ThreadLocalMap, 弱引用, 内存泄漏, remove

### 简短回答
ThreadLocal 通过线程内部的 ThreadLocalMap 保存线程本地变量，Key 是 ThreadLocal 的弱引用。Key 被回收后，Value 仍可能被线程强引用，在线程池场景下形成长期残留，因此使用完必须调用 `remove()`。

### 详细回答
- **实现原理**：每个 Thread 都有一个 ThreadLocalMap，`ThreadLocal.set()` 会把当前线程和变量值关联起来。
- **弱引用设计**：Map 中 Entry 的 Key 是 ThreadLocal 的弱引用。当外部不再持有 ThreadLocal 的强引用时，GC 可以回收 Key，降低 ThreadLocal 实例本身长期泄漏的风险。
- **为什么 Value 仍可能残留**：Key 被回收后，Entry 会变成 Key 为 null 的脏数据，但 Value 仍然被线程持有。如果线程来自线程池且长期不销毁，Value 也可能长期占用内存。
- **解决方案**：把 `remove()` 放在 `finally` 中，确保业务成功、失败或抛异常时都清理线程本地变量。

## 18. Java 线程池核心线程数在运行过程中能修改吗？如何修改？

分类：Java并发
难度：简单
标签：线程池, 动态调整
关键词：setCorePoolSize, 弹性伸缩, 线程震荡

### 简短回答
可以。`ThreadPoolExecutor.setCorePoolSize(int)` 能实时修改核心线程数：新值大于当前值会尝试创建新线程（前提是队列有等待任务），小于当前值时超出部分空闲线程在下次空闲时被回收。Dubbo、Tomcat 的工作线程池都基于此实现运行时调参。

### 详细回答
- **修改方法**：`executor.setCorePoolSize(20)` 一行代码生效，不需要重启或重建线程池。
- **调大**：新值大于当前值时，线程池尝试创建新线程达到目标，前提是队列中有等待任务。
- **调小**：小于当前值时，超出部分的空闲线程在下次空闲时被回收。
- **适用场景**：负载波动大的场景——电商大促期间监控 QPS 动态上调核心线程数扛住突发流量，高峰过去降下来避免资源浪费。
- **注意点**：频繁修改可能引发线程震荡，建议结合监控系统做平滑调整。
- **面试延伸**：这是 ThreadPoolExecutor 区别于固定大小线程池（Executors.newFixedThreadPool）的关键优势；对比直接改 maximumPoolSize 的区别——核心线程是"保底存活"，最大线程是"高峰上限"。
