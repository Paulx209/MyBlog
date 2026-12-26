// These are homepage captions. If an author edits the original summary, use their new text.
export const journalSummaries: Readonly<Record<string, {
  original: string
  versions: readonly [string, string, string]
}>> = {
  'mysql-redis-consistency': {
    original: '比较数据库与缓存的三种更新时序，梳理旧值回填、删除失败和主从延迟，再分析延迟双删、补偿重试、Canal 与 TTL 各自解决的问题。',
    versions: [
      '延迟双删能降低旧值回填的风险，删除缓存失败时则需要重试。',
      '删掉缓存后，并发请求仍可能写回旧值。',
      '删缓存后仍可能写回旧值。',
    ],
  },
  'scheduled-tasks-cdc-push-pull': {
    original: '从定时轮询的时效性与开销出发，比较 Kafka、RabbitMQ 和 RocketMQ 的推拉及背压机制，再把这套视角应用到 MySQL CDC 与 Canal。',
    versions: [
      '轮询要在延迟和开销之间取舍，推送则要在消费者跟不上时放慢速度。',
      '推送要防积压，轮询要控制空转开销。',
      '频繁轮询会增加空跑开销。',
    ],
  },
  'spring-boot-request-capacity': {
    original: '沿 TCP 连接、Tomcat 工作线程和数据库连接池梳理请求链路，区分连接数、请求并发与 QPS，讨论参数调优和虚拟线程的边界。',
    versions: [
      '当请求都在等数据库连接时，增加 Tomcat 工作线程也很难提高吞吐量。',
      '数据库连接耗尽，加线程也难提速。',
      '连接池满了，线程就得等。',
    ],
  },
  'realtime-consistency-xa-at-tcc': {
    original: '从业务允许的不一致窗口出发，比较 XA、AT 与 TCC 的准备、决策和补偿过程，梳理资源占用、幂等与隔离保证的边界。',
    versions: [
      '选择分布式事务方案，要兼顾业务能容忍的不一致时长、资源占用和补偿成本。',
      '选型要看业务能容忍多久的不一致。',
      '事务选型要考虑补偿成本。',
    ],
  },
  'thoughts-on-eventual-consistency': {
    original: '当业务场景中出现短暂的数据不一致情况，如何通过重试幂等状态机来进行补偿，让业务状态最终收敛成正确形态？',
    versions: [
      '用本地消息表防止漏发，用状态机跟踪进度，再靠幂等避免重试时重复执行。',
      '状态机记录进度，幂等让重试更安全。',
      '幂等让操作可以安全重试。',
    ],
  },
}
