INSERT INTO categories (name, slug, icon, description)
SELECT
    '分布式系统',
    'distributed-systems',
    'network',
    '关于一致性、复制、容错与分布式存储的工程实践。'
WHERE NOT EXISTS (
    SELECT 1
    FROM categories
    WHERE slug = 'distributed-systems'
       OR name = '分布式系统'
);

CREATE TEMPORARY TABLE v13_eventually_consistent_article (
    category_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    slug VARCHAR(220) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    content_markdown MEDIUMTEXT NOT NULL,
    status VARCHAR(24) NOT NULL,
    comments_enabled BOOLEAN NOT NULL,
    published_at DATETIME NOT NULL
);

INSERT INTO v13_eventually_consistent_article (
    category_id,
    title,
    slug,
    summary,
    content_markdown,
    status,
    comments_enabled,
    published_at
)
SELECT
    COALESCE(
        (SELECT id FROM categories WHERE slug = 'distributed-systems'),
        (SELECT id FROM categories WHERE name = '分布式系统')
    ),
    'Eventually Consistent - Revisited',
    'eventually-consistent-revisited',
    '全球规模的分布式系统无法回避网络分区，需要在一致性、可用性、性能与冲突处理之间做出明确的工程取舍。',
    '> **来源说明**
>
> - 原作者：Werner Vogels
> - 原始发布日期：2008-12-23
> - 原文：[Eventually Consistent - Revisited](https://www.allthingsdistributed.com/2008/12/eventually_consistent.html)
> - 本文是中文精读与工程化整理，不是官方译文。

## 规模使小概率成为必然

单机系统里极少发生的故障，放到跨机房、跨地区并持续处理海量请求的系统中，迟早都会发生。网络会延迟，节点会重启，链路会被隔离，某个副本也可能暂时落后。设计全球服务时，不能把这些情况当成偶发事故，而要把它们当成正常运行条件的一部分。

复制是提高可用性和读取性能的基础手段。数据拥有多个副本后，一个节点故障不必让服务整体停止，用户也可以从更近的节点读取。但复制并不透明：一次更新从写入节点传播到所有副本需要时间。在传播完成之前，不同客户端可能看到不同版本，这段时间就是不一致窗口。

最终一致性不是“数据永远不一致”。它承诺的是：如果某个对象不再接收新更新，并且系统能够继续通信，那么各个副本最终会收敛到同一个版本。真正需要设计的是窗口有多长、窗口中允许发生什么，以及应用怎样面对旧值和冲突。

## CAP 不是一道脱离场景的选择题

CAP 讨论共享数据系统的三项性质：一致性、可用性和网络分区容忍。当网络分区真实发生时，系统无法同时保证每个请求都得到成功响应，并让所有读操作都像访问同一份最新副本。

一致性优先的系统会在无法确认最新状态时拒绝或延迟请求。调用方得到的是明确失败，但需要重试、排队或降级。可用性优先的系统则允许分区两侧继续处理请求，代价是读取旧值或产生并发版本，等网络恢复后再解决冲突。两种方案都没有免费的正确答案，只有是否符合业务语义。

这里还要区分两个经常混用的概念。CAP 中的一致性描述客户端是否观察到单一、最新的数据视图；ACID 中的一致性描述事务执行前后，数据是否继续满足余额守恒、外键或其他业务约束。一个系统可以维护 ACID 约束，却通过异步副本向部分读取返回旧值；也可以副本同步，却因为业务事务写错而破坏约束。

## 从客户端看到的一致性

一致性最终要落到用户或调用方能观察到什么。下面这些保证不是同义词，也不一定要整套购买。

| 模型 | 客户端能依赖的保证 | 常见用途 |
| --- | --- | --- |
| 强一致 | 写入完成后的读取都返回该写入或更新版本 | 余额扣减、唯一性决策 |
| 弱一致 | 后续读取不保证立即看到新值 | 可丢失或可刷新数据 |
| 最终一致 | 没有新写入时，各副本最终收敛 | DNS、缓存、异步复制 |
| 因果一致 | 具有因果关系的操作按因果顺序可见 | 回复、协作消息 |
| 读己之写 | 当前客户端写入后不会读回更旧版本 | 资料编辑后的确认页 |
| 会话一致 | 同一会话内维持读己之写等保证 | 登录态内的连续操作 |
| 单调读 | 一旦见过某版本，后续不会倒退 | 时间线、配置读取 |
| 单调写 | 同一客户端的写入按提交顺序应用 | 状态机、连续编辑 |

在许多产品中，读己之写和单调读比“所有人立刻看到最新值”更重要。用户保存头像后，自己的页面必须马上显示新头像；其他地区的访客晚几秒看到通常可以接受。把保证收窄到真正需要的观察者，往往能换来更好的可用性和延迟。

会话粘性是一种实用做法：同一会话尽量访问同一个协调节点，从而更容易提供读己之写和单调读。代价是负载均衡和故障切换更复杂。另一种方式是让客户端携带已见版本，拒绝比该版本更旧的读取结果。

## 用 N、W、R 理解副本仲裁

可以用三个数字描述一类副本协议：

```text
N = 保存同一份数据的副本数量
W = 一次写入完成前必须确认的副本数量
R = 一次读取需要查询的副本数量

当 W + R > N 时，读集合与写集合至少有一个副本相交。
```

例如 `N=3, W=2, R=2`，任意成功写入和后续读取的副本集合都会相交；而 `N=3, W=1, R=1` 更偏向低延迟与高可用，但读取可能命中尚未收到更新的副本。提高 `W` 会增加写入等待和失败概率，提高 `R` 会增加读取成本，两者都是可调的工程旋钮。

不过，集合相交本身并不是普适的强一致性证明。它还依赖固定且正确的副本成员关系、读取能够识别已完成写入、版本比较规则可靠，以及并发写冲突得到序列化或合并。如果读取从相交节点拿到多个版本却选择了旧版本，或者成员变更期间集合定义不同，`W + R > N` 也不能自动给出线性一致的结果。

## 网络分区之后，谁负责合并

多数派仲裁会让拥有足够副本的一侧继续服务，让少数派停止写入。这种方式减少冲突，但少数派即使节点仍在运行，也会对其客户端表现为不可用。

有些业务不能接受任何一侧停止。例如购物车允许用户继续添加商品，通常比暂时出现两个版本更重要。分区两侧都可以接收写入，恢复连接后再合并商品集合。这正是 Dynamo 类系统把冲突语义交给应用的一种体现：存储层保存并暴露并发版本，业务层知道“购物车合并”意味着什么。

这种策略不能直接套到所有领域。两次购物车添加往往可以取并集，两次账户扣款却不能靠简单合并得到正确余额。是否选择始终可写，取决于冲突能否被检测、是否存在确定的合并规则，以及错误合并是否可逆。

## Dynamo 带来的真正启发

Dynamo 的价值不只是某种键值存储结构，而是把一致性、持久性、可用性、性能和成本的取舍显式暴露给服务所有者。系统设计者不再假装复制完全透明，而是要求应用知道自己获得了什么保证。

这也解释了为什么“使用最终一致性数据库”不是完整的架构决策。同一个存储系统可以为不同路径配置不同读写仲裁，可以为用户会话提供更强保证，也可以让后台统计接受更长的不一致窗口。正确的粒度通常是具体业务动作，而不是整套系统只有一个一致性标签。

## 工程设计检查清单

在选择一致性策略前，可以逐项回答下面的问题：

1. **业务能容忍多旧的数据？** 用秒、分钟或版本数描述窗口，不要只写“允许延迟”。
2. **谁必须立即看到自己的写入？** 明确用户、设备、会话或所有观察者的范围。
3. **哪些操作可以合并？** 为集合并、最后写入胜出、版本向量或人工处理定义具体语义。
4. **哪些操作必须拒绝？** 余额、库存下限和唯一名额通常需要更强的协调。
5. **如何观测收敛？** 监控复制延迟、旧读比例、冲突数量、修复队列和失败重试。
6. **如何测试分区？** 主动注入延迟、丢包、节点重启和并发写，验证恢复后的最终状态。
7. **客户端如何降级？** 告诉用户数据正在同步，避免用一个看似确定的旧值误导操作。
8. **补偿是否安全？** 重试要具备幂等键，异步修复要能审计并支持回滚。

## 一致性是一份应用合同

最终一致性的关键不是“等一会儿就好了”，而是系统对不一致窗口、读取保证、冲突暴露和收敛方式作出了可验证的承诺。应用开发者必须理解这份承诺，才能决定缓存多久、何时重试、怎样合并，以及哪些路径根本不能接受旧值。

全球规模让分区和延迟无法被彻底消除。成熟的设计不会掩盖这些现实，而会把一致性级别变成清晰的产品与工程选择：在真正需要强协调的地方支付成本，在能够合并和补偿的地方换取可用性，同时让每一种选择都可观察、可测试、可解释。

延伸阅读：[Eventually Consistent - Revisited](https://www.allthingsdistributed.com/2008/12/eventually_consistent.html)。',
    'PUBLISHED',
    FALSE,
    '2026-08-18 00:00:00';

UPDATE posts
SET category_id = (SELECT category_id FROM v13_eventually_consistent_article),
    title = (SELECT title FROM v13_eventually_consistent_article),
    summary = (SELECT summary FROM v13_eventually_consistent_article),
    content_markdown = (SELECT content_markdown FROM v13_eventually_consistent_article),
    cover_url = NULL,
    status = (SELECT status FROM v13_eventually_consistent_article),
    comments_enabled = (SELECT comments_enabled FROM v13_eventually_consistent_article),
    published_at = (SELECT published_at FROM v13_eventually_consistent_article)
WHERE slug = 'eventually-consistent-revisited';

INSERT INTO posts (
    category_id,
    title,
    slug,
    summary,
    content_markdown,
    cover_url,
    status,
    comments_enabled,
    published_at
)
SELECT
    article.category_id,
    article.title,
    article.slug,
    article.summary,
    article.content_markdown,
    NULL,
    article.status,
    article.comments_enabled,
    article.published_at
FROM v13_eventually_consistent_article article
WHERE NOT EXISTS (
    SELECT 1
    FROM posts
    WHERE slug = article.slug
);

DROP TABLE v13_eventually_consistent_article;
