# MyBatis 面试题

> 说明：本文件收录 MyBatis 高频考点，涵盖 #{} 与 ${} 区别、MyBatis-Plus、与 Hibernate 对比、两级缓存机制和插件运行原理等面试常考内容。

## 1. MyBatis 中 #{} 和 ${} 的区别是什么？

分类：MyBatis
难度：简单
标签：MyBatis, SQL 注入
关键词：预编译, PreparedStatement, 占位符, 动态SQL

### 简短回答
`#{}` 是预编译参数占位符，MyBatis 会把它替换成 `?` 再通过 `PreparedStatement` 的 set 方法赋值，能有效防止 SQL 注入；`${}` 是字符串拼接，直接把变量值原样插入 SQL，有注入风险，只能在动态表名、动态排序字段等无法预编译的场景谨慎使用。

### 详细回答
- **预编译原理**：`SELECT * FROM user WHERE id = #{id}` 最终执行的是 `SELECT * FROM user WHERE id = ?`，参数内容不参与 SQL 解析，安全又高效。
- **${} 的风险**：`ORDER BY ${columnName}` 如果传入 `id; DROP TABLE user` 就会执行恶意 SQL；动态表名、动态排序字段是它的典型使用场景。
- **安全要求**：能用 `#{}` 就别碰 `${}`；非用 `${}` 必须做白名单校验，不能让用户随便输入。
- **总结**：`#{}` 走预编译、安全、性能好；`${}` 是拼接、有注入风险、慎用。
- **面试延伸**：MyBatis 的 `foreach` 里 `in` 条件要用 `#{}` 占位，动态列名（order by）才用 `${}`；PreparedStatement 预编译还有 SQL 缓存复用带来的性能收益。

## 2. 什么是 MyBatis-Plus？它有什么作用？它和 MyBatis 有哪些区别？

分类：MyBatis
难度：简单
标签：MyBatis-Plus, ORM
关键词：BaseMapper, QueryWrapper, 自动CRUD, 分页插件

### 简短回答
MyBatis-Plus 是 MyBatis 基础上的增强工具，目标是简化开发、减少模板代码：实体类配注解后 Mapper 继承 BaseMapper 就拥有自动 CRUD 能力，配合条件构造器（QueryWrapper）基本不用写单表 SQL；与 MyBatis 的区别是开发效率更高、内置分页/逻辑删除等功能扩展，但复杂多表关联仍需回退 XML。

### 详细回答
- **自动 CRUD**：Mapper 继承 `BaseMapper` 立刻拥有 `insert`、`deleteById`、`selectList` 等方法，90% 的简单操作不用写 XML 映射。
- **条件构造器**：`QueryWrapper<User> qw = new QueryWrapper<>(); qw.eq("status", 1).like("name", "张"); userMapper.selectList(qw)`，链式拼接 WHERE、LIKE、IN，避免手写字符串 SQL。
- **常用能力**：逻辑删除、自动填充创建时间/更新时间、内置分页插件、SQL 性能分析、租户插件。
- **与 MyBatis 区别**：① 开发效率——MP 把通用操作抽成公共实现，专注复杂 SQL；② 功能扩展——分页插件 PageHelper 在 MyBatis 要配合使用，MP 内置。
- **边界**：复杂多表关联、存储过程还是得回退 XML 或原生方式，MP 只是增强不是替代。
- **选型建议**：项目里大量单表操作用 MP 能省不少活；复杂查询为主的场景保持 MyBatis + XML 更可控。

## 3. MyBatis 与 Hibernate 有哪些不同？

分类：MyBatis
难度：中等
标签：MyBatis, Hibernate, ORM
关键词：全自动, 半自动, SQL 控制, 缓存

### 简短回答
Hibernate 是全自动 ORM（定义实体映射后自动生成 SQL，连事务都管），适合业务规则稳定、表结构规范的项目；MyBatis 是半自动 ORM（SQL 自己写，通过 XML/注解做参数和结果映射），SQL 掌控力强，适合高并发、复杂查询的互联网项目。

### 详细回答
- **自动化程度**：Hibernate 用 `Session.save(entity)` 就能存库，自动生成执行 SQL；MyBatis 必须自己写 SQL，通过 XML 或注解映射。
- **数据库差异**：Hibernate 用 HQL 抹平数据库差异，跨数据库迁移成本低；MyBatis 直接暴露 SQL，灵活性高但换数据库可能要重写语句。
- **缓存体系**：Hibernate 有完整的一级、二级缓存；MyBatis 缓存功能相对简单（详见缓存机制一题）。
- **场景对比**：报表查询这种字段多、条件动态拼接的场景，Hibernate 的 SQL 不透明很难搞定；MyBatis 写原生 SQL 配合 `<if>`、`<choose>` 动态标签干净利落。
- **总结**：追求开发效率、少写 SQL 用 Hibernate；需要精细控制 SQL、应对复杂场景就上 MyBatis。
- **面试延伸**：互联网公司普遍选 MyBatis 是因为对 SQL 掌控力强、易针对慢查询做优化，Hibernate 在大厂使用比例明显下降。

## 4. 说说 MyBatis 的缓存机制？

分类：MyBatis
难度：中等
标签：MyBatis, 缓存
关键词：一级缓存, 二级缓存, SqlSession, 脏数据

### 简短回答
MyBatis 缓存分两级：一级缓存默认开启、作用域是 SqlSession 级别（底层是 HashMap，执行 commit/update/close 即清空）；二级缓存跨 SqlSession、需手动开启（Mapper 实现 Serializable + 配置 `<cache/>`），读多写少场景配合 TTL 使用，设计不好会出脏数据。

### 详细回答
- **一级缓存**：默认开启，作用域 SqlSession。同一 SqlSession 执行相同 SQL、相同参数，第二次查询直接从内存取结果。底层是 HashMap，key 为 MappedStatement ID + 查询参数；执行 commit、update 或 close 后清空。
- **二级缓存**：跨 SqlSession，通常集成 Redis、Ehcache；需手动开启，对应 Mapper 类实现 `Serializable`，配置文件加 `<cache/>`；多个会话查相同 Mapper 和参数先看二级缓存。
- **脏数据风险**：A 会话更新了数据还没提交，B 会话从缓存读旧值。一般读多写少场景用（商品信息），配合 TTL 控制失效时间。
- **执行链路**：`CachingExecutor` 每次执行先问 cache 有没有，没有再委托 `BaseExecutor` 查数据库。
- **建议**：真高并发场景用 Redis 自定义缓存策略，比 MyBatis 默认更可控；一级缓存防一次会话重复查，二级缓存扛住多个会话重复请求。

## 5. 简述 MyBatis 的插件运行原理，以及如何编写一个插件？

分类：MyBatis
难度：困难
标签：MyBatis, 插件, 拦截器
关键词：Executor, StatementHandler, 动态代理, @Signature, 责任链

### 简短回答
MyBatis 插件本质是拦截器机制：用动态代理对四大核心对象（Executor、StatementHandler、ParameterHandler、ResultSetHandler）的方法调用进行增强。编写插件 = 实现 Interceptor 接口 + 用 @Signature 声明拦截目标 + 在 mybatis-config.xml 注册。

### 详细回答
- **四大核心对象**：Executor（执行器）、StatementHandler（语句处理器）、ParameterHandler（参数处理）、ResultSetHandler（结果集处理），插件通过动态代理在关键方法执行时回调 `intercept` 方法。
- **编写步骤**：① 实现 `Interceptor` 接口，重写 `intercept` 方法写增强逻辑（如打印 SQL 执行耗时）；② 用 `@Signature` 注解声明拦截哪个类的哪个方法（如 `StatementHandler.prepare`）；③ 在 mybatis-config.xml 注册或用编程式配置。
- **代码示例**：`@Intercepts({@Signature(type = StatementHandler.class, method = "prepare", args = {Connection.class, Integer.class})})`，intercept 里 `invocation.proceed()` 执行原方法，finally 中统计耗时。
- **责任链**：多个插件按注册顺序依次执行；代理逻辑由 `Plugin.wrap` 触发，判断对象是否匹配 @Signature 声明的目标，匹配就包一层代理。
- **创建时机**：创建四大对象时调用 `interceptorChain.pluginAll()` 把所有插件套上去，返回被代理后的实例。
- **面试延伸**：PageHelper 分页插件、SQL 性能分析插件都是基于此机制实现；注意插件不要乱拦截，目标越明确越好，否则影响性能。

