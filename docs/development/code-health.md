# 答题与结算边界

## 数学书答案协议

- 入口：`quiz/QuizLauncher.java#openQuiz`、`menu/BookshelfQuizMenu.java#clickMenuButton`，Java路径均相对`src/main/java/com/freshfish/mathmaster/`。
- 开屏数据直接发送正确答案文本、错误答案文本和 `correctOption`，客户端无需求解题目即可知道正确按钮。服务端核对菜单持有者、当前菜单、存活与旁观状态、按钮索引和本题是否已答。协议仍未限制开题至作答的最短间隔或连续请求频率。
- 个人奖励与学习笔记的溢出、补发和冷却见[多人结算](../systems/quiz-banks.md#多人结算)。奖励发放仍遵守各题库和每日领取次数限制。

## 污染满值结算

- 入口：`pollution/DigitalPollutionManager.java#add`、`event/ConfirmedDeathEffects.java#hurtAndConfirm`。
- 实际死亡后才清零、发成就和使非玩家生成9；伤害/死亡取消保留100并按至少20tick重试。跨维度保护仍等待原版确认；满值HUD使用既有负载同步。
- 同时检查真实死亡事件的最终取消结果；ServerPlayer不设置普通生物DYING姿态，使用其实际事件和存活结果确认。
- 规则、兼容与聚焦检查见[死亡结算](death-settlement.md)。

## 三项击杀副作用

- 入口：`event/AxiomPassiveHandler.java#onDigitalMobKilled/#onIntelligentCreatureKilled`、`event/DigitalPollutionHandler.java#onLivingDeath`。
- 这些处理器在可取消的死亡事件中保留资格快照，本维度Post tick确认最终未取消、目标实际死亡后，再生成皮亚诺后继数字、掉算术核心或收取8/9击杀污染。后置取消及复活不再执行这些副作用。
- NeoForge21.1.248本地源码`CommonHooks.onLivingDeath`在整次事件分发后才读取取消结果；改成`LOWEST`也无法保证晚于同优先级后注册的处理器。
- `ConfirmedDeathEffects`按实体/事件/副作用去重并清理临时队列；核心实际生成被取消时不收污染。N祭坛、少女、逆元和素数标记继承入口未改写。

## 答题提醒缓存

`antiaddiction/AntiAddictionManager` 按 UUID 保留最近 10 分钟的答题记录。短暂离线后仍能接续计数。每 1,200 刻清理过期记录与空队列，触发提醒即移除该玩家的记录，停服清空全部缓存。详见[答题休息提醒](../systems/quiz-banks.md#答题休息提醒)。
