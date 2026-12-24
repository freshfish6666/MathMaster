# 存档与网络兼容

保留现有注册ID、NBT键、物品组件、公理枚举编号和网络字段顺序。新增数据通过兼容追加接入，旧数据缺字段使用对应默认值，玩家公理与临时战斗状态不恢复正在施放；实体独立演出的保存规则见下文。下述Java路径相对 `src/main/java/com/freshfish/mathmaster/`；具体序列化以对应源码为准。

## 成就树

[成就树](../systems/advancements.md)复用原版进度存档。`quiz/root` 保留原条件 `answered_question`。仅 `algebra/root` 从进入下界改为发现遗迹，条件键由 `completed` 改为 `found_nether_gateway`，原版进度更新时忽略旧的进入记录。登录时按可验证的现状补记 IQ 里程碑、成功洞悉、普通祭坛解锁与高污染，不推断过去的击杀、制作或连续答题。

- `quiz_progress` 兼容追加有符号 byte `answer_streak`（−5～30）和 `banks.<题库>.wrong_options`。按题号保存默认语言三个错项排序后的位掩码，完成后清空。缺省为 0 和空，题库网络布局不变。
- 几何持有者的 `GeometryContributors`、N 祭坛的 `Contributors` 是 UUID 列表。旧档缺省为空。加法逆元 `mathmaster_additive_inverse_links` 的 `links` 与 `pending_deaths` 记录可选 UUID `caster`，旧链接依然生效，不推断施法者。
- 各维度 `mathmaster_collatz_trees` 可选 `planters` 保存树苗位置 `pos` 和种植者 UUID `player`，扎根后转至对应生长树的 `planter`。树苗被移除或树已分叉时释放记录。旧树无归属。
- 「数学之旅」复用 `geometry/root`。各分支保留原进度 ID 和条件键，变更父节点不清空已完成或部分完成的进度。原版读取旧测试档时会忽略已移除的 `geometry/prime`、`geometry/pistol`、`geometry/twins`、`algebra/class_rep`，可能记录缺失进度警告。
- 主世界 `mathmaster_pending_advancements` 的 `entries` 保留 UUID `player` 与模组内路径 `path`，可选 `due` 为演出结束时的主世界游戏刻。到时仍离线则转入普通登录补发。无 `due` 的旧记录沿用原规则。战中公理计数只驻留内存。
- 数字世界的 `digital/solutions` 由原版进度保存四个独立条件 `zenith`、`flower`、`zero`、`steve`。首次吸收沿用 Steve 奖励的 `absorbed`，可补「你好」，不据此推定击败记录。风弹起跳只跟踪当前腾空。
- 玩家死亡保留区 `PlayerPersisted` 中的 `mathmaster:valley_views` 按区域 long 的十进制字符串记录初见形态 byte（1 童话，2 背面），成就完成后移除。小花 Boss 的 `Contributors` 保存本株伤害贡献者 UUID，回满或恢复休眠后清空。
- 数字维度 `mathmaster_returning_courts.courts[].contributors` 保存未完成庭院的观测者 UUID，补环后转入演出补发。`mathmaster_city_husks.Encounters[].Contributors` 保存本城开箱、被锁定和成功闪光的参与者 UUID，显影解除或击杀后清空。旧档缺省均为空，不推断过去的贡献。
- 末地页的 `end/familiar` 用原版条件键 `captive`、`identity` 分别保存两次交谈，独立于下界的刑场存活判定。`end/clones` 用 `clone_1`～`clone_4` 累计击杀。殿堂守卫用可选 `FourContributors` UUID 列表记录跨阶段贡献，旧档缺省为空。雷狱每次施法单独计算，不写存档。通关成就以本人的成功返回为准，不按共享梦境进度批量补发。
- 代数受刑者追加 `AlgebraContributors` UUID 列表，缺省为空。双 Boss 交战时刻和对手实体 ID 仅驻留内存。刑场召唤成功的 Boss、已交谈的少女在实体持久数据中记录 `mathmaster_scaffold_origin`（下界结构起始区块 long）。主世界 `mathmaster_scaffold_witnesses` 的 `visits` 记录 `site`、`girl`、`player`。缺失时不推断旧交谈或召唤地点，无新增网络包。

## 附件与玩家数据

`init/ModAttachments.java` 注册以下 `mathmaster:` 玩家附件（区块附件见数字污染的末地石）：

| ID | 数据入口 | 死亡复制与同步 |
|---|---|---|
| intelligence | `intelligence/IntelligenceData.java` | copyOnDeath，仅本人同步 |
| highest_tier_reward | `reward/HighestTierRewardData.java` | copyOnDeath，不同步 |
| quiz_purification | `reward/QuizPurification.java` 的 `game_day` 为主世界日序，`used` 为已净化的 0～50 点。旧档默认未使用 | copyOnDeath，不同步 |
| luoshu_order | `menu/LuoshuMenu.java`，九个整数按行保存 1～9 的排列，固定中央 5。旧排列仅交换 5 和中央格，缺失或排列无效时重新洗牌，成功发放后清除 | copyOnDeath，仅服务端持久化，不保存物品 |
| photo_ready_at | `event/PhotoAbility.java`，切线冷却结束的游戏刻，Long，缺失即就绪 | copyOnDeath，仅向本人同步 VarLong，到期清除 |
| photo_pose | 旧日合影的动作，缺失为普通，1 抛物线上升，2 切线 | 不持久化，仅向其他追踪玩家同步 VarInt |
| geometry_set_reward | `reward/GeometrySetRewardData.java` | copyOnDeath，不同步 |
| killed_captive_girl | boolean；`init/ModAttachments.java`，写入 `entity/CaptiveGirlEntity.java#die` | copyOnDeath，仅服务端保存，不同步 |
| algebra_digitization | `axiom/AlgebraDigitizationData.java` | 不copyOnDeath，仅服务端保存，不同步 |
| accessory_returns | `item/AccessoryReturns.java` | copyOnDeath，仅服务端保存，不同步 |
| four_power | boolean，缺省为 false，首次吸收光团时由 `entity/FourPowerOrb.java` 写入 | copyOnDeath，资格保存在服务端 |
| steve_reward | `reward/SteveRewardData.java` 的 `absorbed` 记录本人是否吸收过 Steve 光球，缺省为 false。`pending` 和 `deliver_at` 仅控制罗素集合待发份数和发放时刻 | copyOnDeath，资格保存在服务端 |
| quiz_progress | `quiz/QuizProgressData.java` | copyOnDeath，仅本人同步 |
| pending_quiz_rewards | `reward/PersonalRewards.java` 保存[背包装不下或死亡当刻待补发的个人物品](../systems/quiz-banks.md#多人结算)，不含主动领取的学习笔记。列表每项的 `item` 为带组件的单件物品，`count` 为正整数总数。同物品同组件合并，旧档缺省为空，发完移除 | copyOnDeath，不同步 |
| insight_results | `intellect/InsightResultData.java` | copyOnDeath，不同步 |
| digital_pollution | `pollution/DigitalPollutionData.java`，可选 `digital_sleep_day` 记录最近一次数字维度睡眠结算日，`digital_sleep_ticks` 记录 3600 刻周期内的进度。旧档默认未结算、进度 0 | copyOnDeath，不同步 |
| purifying_drinks | `pollution/PurifyingDrinks.java` 保存奶蜜和果茶冷却结束刻 `shared_ready_at`、`tea_ready_at` 及下一次净化刻 `next_pulse_at`。缺失默认无冷却，无持续效果 | copyOnDeath，死亡重生清除后续净化。登录和重生通过原版物品冷却恢复果茶显示 |
| axiom_skill_data | `axiom/AxiomSkillData.java` | copyOnDeath，不同步 |
| prime_mark | `axiom/PrimeMarkData.java` | 不copyOnDeath，向追踪者同步 |
| zenos_dream_return | `dimension/ZenosDreamReturnData.java` | 不copyOnDeath，不同步；非死亡入场返回记录 |
| digital_portal_return | `dimension/DigitalDimension.java` | 仅保留旧存档的原维度和落脚格编码，入门不再写入或使用该记录，不随死亡复制或同步 |

这些是内部存储，不作为跨模组公共契约。

Curios 的 `trinkets` 栏有两个独立的永久修饰符，各加 1 格。`four_power` 对应 `mathmaster:four_power_trinket`，`steve_reward.absorbed` 对应 `mathmaster:steve_power_trinket`。服务端在首次吸收时调用 `event/AccessoryRules#syncPowerSlots`，并在玩家刻开始时补齐旧存档和重生玩家缺少的修饰符。旧档已记录吸收即可补齐，不依赖成就、演出或罗素集合发放状态。栏位 ID、基础容量、其他来源的修饰符以及原有装备掉落规则保持不变。Curios 负责保存和同步栏位。

- 智识当前保存long `total_experience`，读取时优先该键；否则用旧 `iq`（缺失时用 `level`）及 `experience` 迁移。累计经验限制在IQ30～200对应范围，同步为一个VarLong。
- 洞悉保存long `completed_insights/cumulative_correct_answers/cumulative_questions`、int `last_correct_answers/last_total_questions`、字符串列表 `successfully_insight_entity_types`、boolean `n_altar_unlocked`。成功种类上限4096，重复种类不重复计数；解锁缺失默认false，符合门槛时由服务端解锁，已解锁不因IQ变化撤销。详见 [N祭坛](../overworld/n-altar.md)。
- 几何集合进度保存boolean `second_in_pair/prism_guaranteed`。缺失默认首组第一件；第二项只有second_in_pair为true才有效。进度属于开启者，死亡/重登保留，不绑定交易的袋子。详见 [几何集合](../equipment/geometry-set.md)。
- 少女击杀记录是 `neoforge:attachments` 下独立 `mathmaster:killed_captive_girl` boolean（Codec.BOOL），缺失默认false；确认击杀后置true，玩家死亡复制及原版UUID玩家存档保留。不迁移已有附件、不回填旧击杀统计、不新增同步或网络编码。归属与触发条件见 [少女](../nether/captive-girl.md)。

## 公理匣与集合组件

公理匣使用原版 `minecraft:container` 保存全部笔记组件，CUSTOM_DATA 保留 `mathmaster_selected_axiom`，只追加 `mathmaster_axiom_case_layout=1`。未标记的旧匣按类型迁移。超额、冲突、未定义或被棱镜替换的笔记按原组件返还，满包时保留在原匣的 CONTAINER 尾部，重新开匣时再尝试返还。有效装备读取统一通过 `axiom/AxiomCaseContents.java`，尾部物品不提供技能。入口为 `item/AxiomCaseItem.java` 和 `menu/AxiomCaseMenu.java`，详见[匣子](../systems/axiom-case.md)。

几何集合沿用 `mathmaster:set`，只追加CUSTOM_DATA字符串 `mathmaster_set_type:"geometry"`。原普通集合与未知类型不转换，不新增注册物品或创造变体。普通名称、纹理和未知组件保持。奖励发放失败回滚物品及全部组件，不推进保底。入口 `item/SetItem.java`。

代数集合使用同一物品和 `mathmaster_set_type:"algebra"`，不改几何保底或未知类型。全部集合及空集的防火来自物品默认 `minecraft:fire_resistant` 组件；常规旧存档物品继承新默认属性，不批量改写已保存物品。入口 `item/SetItem.java`、`item/EmptySetItem.java`。

反证之盾在CUSTOM_DATA追加int `mathmaster_refutation_charge`，限幅0～300，缺失按0，保留其他字段。1秒主动防御为运行期状态，不跨死亡/离线/维度恢复。素数手枪连段不写物品或玩家NBT，重连与重启后重新开始；原有输入负载编码保持。

## 冷却、回归锚点与运行时状态

`axiom/AxiomSkillData.java` 保存int tick冷却：

`addition_commutativity_cooldown`、`additive_inverse_cooldown`、`euclid_prime_infinity_cooldown`、`playfair_cooldown`、`involution_cooldown`、`geodesic_cooldown`、`prime_combo_cooldown`、`return_cooldown`、`prism_beam_cooldown`。

读取时缺失为0、负值归0。`axiom/AxiomCooldownHandler.java` 每服务端玩家Post tick统一推进；卸匣不暂停。素数连击活动态、测地线飞行态、回归及棱镜蓄力不保存。逆元链接另由 `axiom/InverseLinkSavedData.java` 保留待结算死亡，不能用活动态清理替代。

`return_anchors` 是Compound，含int `selected`（无选择−1）和Compound列表 `slots`；每项为int `slot`、string `dimension`、double `x/y/z`。最多5槽，降级只隐藏，不删除；非法槽/维度/非有限坐标跳过，坐标绝对值≤30,000,000。隐藏选中项归−1，隐藏坐标不发客户端。入口 `axiom/ReturnAnchorData.java`，详见 [回归](../systems/return.md)。

污染满值遭跨维度传送保护或其他伤害/死亡取消时保留value=100或150，由玩家的 `four_power` 资格判断。确认实际死亡才清零，跨维度等待原版确认，其他失败至少间隔20tick重试。污染附件的 `value` 读取范围为0～150，字段保持，重试时刻、重入标志及三项击杀副作用队列均只在运行期保存。入口 `pollution/DigitalPollutionManager.java/DigitalPollutionData.java`、`event/ConfirmedDeathEffects.java`、`axiom/ReturnSkill.java`。详见 [死亡结算](death-settlement.md)。

## 网络与菜单编码

公理枚举末尾追加新公理，不移动旧演绎编号。已有包ID和编码不改；新增包独立注册，字段读写顺序一致。以下是相关固定编码：

| 入口 | 编码顺序 |
|---|---|
| `item/AxiomCaseItem.java` 开屏，`menu/AxiomCaseMenu.java` 读取 | VarInt menuCapacity → VarInt sourceSlot；档位标记3/6/9仍映射3+3/4+4/5+5，来源主手为selected、副手为SLOT_OFFHAND |
| `network/SelectAxiomSkillPayload.java` | UTF axiomId |
| `menu/LuoshuMenu.java` | 原版按钮号为首格 × 9 + 次格，两格均从 0 编号。菜单数据 0～8 为九个可见编号（0 缺片），9 为状态（0 拼图、1 无空位、2 已发合影）。没有额外的自定义网络包。 |
| `network/UseAxiomSkillPayload.java` | boolean pressed |
| `network/PrismControlPayload.java` | boolean held |
| `network/PrismBeamStatePayload.java` | VarInt entityId → VarInt phase → VarInt ticks → double origin.x/y/z → double direction.x/y/z → double length |
| `network/PrimeComboStatePayload.java` | VarInt prime → VarInt remainingTicks |
| `network/PrimePistolInputPayload.java` | byte action → unsigned byte slot → float yaw → float pitch；原 `prime_pistol_input`，编码10字节保持 |
| `network/PrimePistolFeedbackPayload.java` | byte action → unsigned byte slot；新增S2C `prime_pistol_feedback`，编码2字节；COUNT/FIRE/RESET为0/1/2，仅操作者动作反馈，不含计数或开火资格 |
| `network/ReturnControlPayload.java` | VarInt action → VarInt slot；SELECT/RECORD/DELETE/CLOSE/HEARTBEAT/CANCEL依次为0～5 |
| `network/ReturnAnchorsPayload.java` | boolean open → VarInt level → VarInt selected → VarInt size；每槽boolean present，非空槽再写ResourceLocation dimension → double x/y/z |
| `network/GeodesicControlPayload.java` | boolean held |
| `network/GeodesicStatePayload.java` | VarInt level → boolean originalNoGravity |
| `network/DigitalMusicAreaPayload.java` | 可选下行 VarInt 区域编号。荒原、叠城、回阶之庭、地海、矿洞、花谷、考拉兹之森与其他依次为 0～7 |

相关负载均使用registrar版本"1"。新增 `prime_combo_state` 只发本人；`return_control/return_anchors` 与 `geodesic_control/geodesic_state` 独立追加；棱镜 `prism_control/prism_beam_state` 不替换旧包。回归快照level可为0或2～5，size必须等于level，selected为−1或有效槽，隐藏坐标留服务端。测地线状态level为0时停止/重置短跳落伤，2～5时允许飞行；heartbeat只能维持已开始的施放。修改时读取对应实际STREAM_CODEC。

## 代数之环与重复饰品

追加附件 `mathmaster:algebra_digitization`：int remaining限幅0～200，int fee限幅0～3；缺键0，剩余0时fee归0。只按在线玩家tick推进，不保存绝对到期时间，跨维度/摘环保留，死亡不复制；不与数字化污染药水或原污染附件混用，无新增同步负载。

追加附件 `mathmaster:accessory_returns`：Compound列表pending保存原生ItemStack组件，死亡复制；只在背包有空位时发放，保留满包/旧重复件完整物品。入口 `axiom/AlgebraDigitizationData`、`item/AccessoryReturns`、`init/ModAttachments`。

代数集合继续用 `mathmaster:set`，仅增加 `mathmaster_set_type:"algebra"`，几何/未知类型与几何配对保底记录保持。

## 数字污染的末地石

数字污染的末地石追加独立方块/物品`mathmaster:digitally_polluted_end_stone`及boolean方块状态`active`；当前位置使用原版区块保存，无方块实体。玩家吸引资格、移动冷却与已加载位置索引不保存，重载后重新判断。

六面传播兼容追加区块附件`mathmaster:polluted_end_stone_spread`：Compound内long[] `positions`（BlockPos打包坐标）及int[] `remaining`（1～200tick），读取较短数组长度、重复坐标取最后、剩余限幅。仅保存已加载时间的剩余间隔，移动携带，卸载/关服暂停，不保存绝对世界到期时间、不补算离线。加载时剔除与区块真实方块不符的项；旧存档无附件的污染末地石完整等待200tick，不批量转换旧世界末地石。只有实际传播成功才将相接的普通末地石转换；既有玩家附件、NBT键及网络编码保持，无新增同步包。入口`block/DigitallyPollutedEndStoneBlock`、`pollution/PollutedEndStoneMovement/PollutedEndStoneSpread/PollutedEndStoneSpreadData`、`init/ModAttachments`，详见[专题](../end/polluted-end-stone.md)。

## 芝诺之梦

终点音乐离场新增独立下行`mathmaster:zenos_dream_exit_music`，仅一个boolean exiting（成功离场前true，传送被取消则false）。不改原音乐/天气/黑雾包，不新增存档字段；已播放跑酷声道跨正常终点传送保留约3秒渐出，普通清理行为保持。入口/生命周期见[跑酷专题](../zenos-dream/zenos-dream-parkour.md)。

管理员reset兼容追加独立世代SavedData、LONG区块附件及实体世代标记；旧缺失均为0，未执行reset时不恢复旧地形。reset明确清除本轮进度/全体完成和待发记录，保留玩家物品及外界记录；旧维度文件不删除，未加载旧区块/实体按世代失效。具体字段和恢复预算见[重置专题](../zenos-dream/zenos-dream-reset.md)，原有负载布局不变。

黑雾追逐兼容追加独立维度SavedData `mathmaster_zenos_dream_black_fog`的int `elapsed_ticks`（−1未开始，0～2880推进/永久停止，缺失或错误类型默认−1、数值限幅）。不改旧进度、地图、玩家返回或奖励；旧ready场地首次从X=0启动，原点不回退。新增独立下行`mathmaster:zenos_dream_black_fog`仅一个带符号VarInt，不修改原音乐/天气包。新增同名独立伤害类型及8个原版伤害标签增量，原伤害定义保持；个人接触计时只在运行期存在。入口/完整规则见[黑雾专题](../zenos-dream/zenos-dream-black-fog.md)。

清场后氛围从既有遭遇战complete/地图ready派生，不追加存档字段，不写共享原版天气。新增独立下行`mathmaster:zenos_dream_atmosphere`依次为boolean storm、boolean music，两字节；原`zenos_dream_music`仍为一个boolean。登录/重生/换维度强制同步，普通tick只发变化，离线/停服清发送缓存。客户端天气/音流/闪电只在梦境生效、离开清理，原返回/奖励/进度编码不改；完整规则见[跑酷专题](../zenos-dream/zenos-dream-parkour.md)。

跑酷兼容追加原进度的int `parkour_checkpoint`（0/3/4/5，缺失0），保留first/second两个旧boolean。新增SavedData `mathmaster_zenos_dream_parkour`保存20区块生成游标、永久完成UUID及待发UUID；库存仍为原生物品，悖论集合沿用`mathmaster:set`/`mathmaster_set_type:"paradox"`。不改变既有物品/附件ID、返回字段或网络编码；旧已完成遭遇战自动补建一次，已建地图不重放。完整字段/解码规则见[跑酷专题](../zenos-dream/zenos-dream-parkour.md)。

数蚀浮岛追加独立结构/处理器类型，源模板逐字节保留。奖励long种子与五箱本地坐标内联在原版结构部件processors内，库存由原版箱子保存；分区块生成/重启保持同一排列，已取不补。只影响新区块，无旧世界回填、附件或网络编码变动；字段与入口见[浮岛专题](../end/corrupted-sky-island.md)。

追加物品`mathmaster:dream_top`，原生ItemStack保存，无耐久/自定义NBT或网络负载。`mathmaster:in_dream`仅客户端按渲染所在世界选择静态/动画模型，不保存“曾入梦”字段。床入场复用原返回附件和存档点；临时指令只保留管理员enter/leave，普通主动跨维度退出被拒绝，死亡/离线托管返回规则保持；细则见[陀螺](../zenos-dream/dream-top.md)。

沿用SavedData `mathmaster_zenos_dream_encounter`，波次上限5、名单上限21、波间剩余上限60tick；members追加kind保存单个槽位的种类，原UUID/生成/结算/区块字段保持。旧已完成三波不重置，未完成旧成员按原波次推断种类后续战，后续新波按新表；原怪物int波次标记不变。新增独立下行`mathmaster:zenos_dream_music`仅一个boolean，不改原负载编码。完整范围/缺省/入口见[遭遇战专题](../zenos-dream/zenos-dream-encounter.md)。

玩家persistentData兼容追加boolean `mathmaster_zenos_dream_death_keeps_inventory`，缺省false；确认梦境死亡后置true，外界原生重生复制完成即从新旧对象移除。用于死后退出/重启仍保留库存、Curios装备与精确经验，不储存物品副本、不改全球keepInventory或已有NBT键/网络编码。入口`dimension/ZenosDreamDeath`、`mixin/ZenosDreamDeathMixin/ZenosDreamKeepRuleMixin`。

梦境维度SavedData `mathmaster_zenos_dream_progress`保留boolean `first_activated`，兼容追加boolean `second_activated`，各缺省false；旧第一点进度保留，第二点为true时第一点同时视作已激活。共享且重启保留，不影响外界重生点；准确脚点第一（0，1，0）、第二（27，1，0）。入口`dimension/ZenosDreamProgress/ZenosDreamCheckpoints`。活实体persistentData追加int `mathmaster_zenos_dream_water_return_ticks`（1～60已加载tick，缺失未触发），保存触水返回剩余时间，卸载/关服暂停；成功返回/死亡/离开梦境/玩家离线清除，不复制库存或污染状态，不改既有字段或网络编码。

原区块Codec.BOOL附件`mathmaster:zenos_dream_water_filled`注册和旧值保留，当前不再补水或写该标记。新生成器为46空气层+15污染水层，水Y=-18～-4；不迁移旧测试世界、不清水或更改已保存生成器。入口`dimension/ZenosDreamWater`、`init/ModAttachments`。视距限制仅用原版缓存半径包，无新增字段或编码。

兼容追加维度/维度类型/群系及客户端效果ID`mathmaster:zenos_dream`，共享世界位于`dimensions/mathmaster/zenos_dream/`，不迁移旧维度或地形。内部玩家附件`mathmaster:zenos_dream_return`保存string `dimension`、double `x/y/z`、float `yaw/pitch`；缺失默认空记录，缺字段/错误类型/非法ID/自身维度/非有限数/坐标绝对值>30,000,000拒绝。不同步、不copyOnDeath，其他NBT/网络编码保持。非死亡成功退出清记录，退出游戏前返回并保存外界位置，异常梦境存档重登恢复；死亡沿用外界正常重生。环境配置缺该新维度时默认5，显式覆盖/空列表全局关闭保留，不重写旧配置。入口`dimension/ZenosDream/ZenosDreamReturnData`、`init/ModAttachments`、`pollution/DimensionPollutionLevels`；详见[专题](../zenos-dream/README.md)。

## 零点之井

- 自然结构 `mathmaster:zero_well` 按分片 `mathmaster:zero_well_tile` 存档，保留 `structure/zero_well/v1/` 模板。分片的 `Well` 为井心坐标 long，放置守门人的分片写 `KeeperPlaced`。守门人实体 `mathmaster:well_keeper` 使用原版 `Pos`，另存 `Well` 坐标及 `RestingYaw`。旧区块不补建。
- 各维度 `data/mathmaster_zero_wells.dat` 以 `wells` 列表存每井进度。`center` 为井心 Y=62 的压缩坐标，`north/east/south/west` 按槽位**朝向井心的方向**保存物品路径字符串。空槽省略，忽略无效或重复类型。方块的 `projection` 只供显示，加载后由进度校准。原物不进存档容器。
- `mathmaster:well_keeper_dialogue` 由服务端向交互者发送实体 ID（VarInt）和是否已集齐（布尔值）。对白选择只用于客户端展示。地海罗盘保留原 ID，旧物品无需转换，定位后写原版 `minecraft:lodestone_tracker`，`tracked=false`，不依赖磁石。

详见[零点之井](../digital-dimension/zero-well.md)。

## 回阶之庭

已有结构起点仍按子片 `Template` 读取 `returning_court/v1/`。保留 `Rot`、`CourtX`、`CourtZ` 和旧资源，只有 `v2` 起点启用观测和觉醒。

数字维度的 `mathmaster_returning_courts` 由 `dimension/CourtProgress` 读写。根字段 `sky_awakened` 为布尔值，首次有演出到达第 280 刻时置真。各庭院独立记录在 `courts` 列表中。

| 条目字段 | 含义 |
| --- | --- |
| `origin` | 填充后结构最小角的 BlockPos long，作为庭院键。 |
| `rounds` | int，当前为 5，区分旧三轮通关和新三轮进度。 |
| `solved` | int，五轮完成掩码依次为 0、1、3、7、15、31。个人注视和提示计时不持久化。 |
| `order` | 首次访问起保存五个不重复的观测点索引（int 数组），完成后移除。索引顺序为高架左端、右侧悬亭、后方横廊、高架右端、主阶左侧。 |
| `built` | int，低 20 位对应 `CourtAwakening.SLICES` 的稳定顺序，前两位补环，其余 18 位建观星台。 |
| `growth` | 存在部分放置进度时保存 20 个 int，与各片一一对应，记录按 `CourtGrowth` 次序已处理的格数。已完成的片优先认 `built`，完成全部放置后移除。 |
| `rewards` | int，低三位依次为日、天顶、月三个箱位。箱子方块实体另记 `mathmaster:returning_court_reward` 表 ID，用于区块先存盘时识别已开箱的奖励。 |
| `show_start`、`rotation` | 仅演出进行中保存。前者为最后一处观测完成时的 `gameTime`（long，0 有效），后者为 `Rotation.name()` 字符串。 |

三个掩码缺失时按 0 读取。缺少 `rounds` 且没有五项 `order` 的旧档，`solved=7` 视作已完成，保留建造、奖励、演出时钟。未通关的旧三项顺序会在末尾随机补齐两项，原三项顺序不变。更早的旧档缺少 `order` 时，原日、月、天三位按已亮起的数量折为已过轮数，对应的索引放在顺序开头，其余从剩余位置抽取。旧版 P1 已通关庭院没有 `show_start`，沿用已切换的天空，不补演。读取时旋转缺失或无效的已通关条目也按演出已结束处理，等待重访确认实际朝向。旧版缺少 `growth` 时跳过已完成片，其他片从头检查，只填空格。

重启按当前 `gameTime` 与起始刻之差恢复。服务器只逐刻推进有活动时钟的庭院，达到 400 刻或发现起始刻晚于当前游戏时间就结束并移除时钟。无人时照常交接天空，不为补建而加载区块。演出结束后缺少的建筑片和箱位在重访时按掩码续放。[演出时间表](../digital-dimension/wasteland/returning-court.md#补环与奖励)由 `dimension/CourtShow` 定义。

庭院网络负载均使用版本 `"1"`，按连接协商的可选频道发送。观测、观演保护、切换天空与发奖都由服务端判定。

- `mathmaster:court_state` 沿用 P1 字段布局，先写天空状态与是否在庭院两个布尔值。仅在庭院内追加结构最小角、旋转枚举、轮次掩码、全庭共享的当前目标索引（0～4，完成为 −1）、个人注视刻数和奖励掩码，最后四项各一字节。目标索引在远处也会发送，后续轮次不提前发送。新版玩法需使用匹配的客户端。天空切换时也更新庭院外的数字维度玩家。
- `mathmaster:court_show` 单独写入结构最小角 BlockPos 和起始刻 VarLong。解谜完成、晚入或重返仍在演出的庭院时，先发状态，再发原始起始刻。客户端按游戏时间对齐，天空和奖励变化不重发时钟。已结束的庭院、庭院外或只支持旧频道的客户端只接收状态。
- `mathmaster:court_watch` 下行结构最小角、起始刻和个人观演开关。仅解开第五轮时的在场玩家有机会在状态、时钟之后收到开场指令。缺少任意观演频道时保持自由视角。
- `mathmaster:court_leave` 上行结构最小角和起始刻。仅能退出发送者自己的匹配场次。个人名单只驻留服务端内存，重启后不重建保护或接管镜头。

- `mathmaster:zenith` 可选下行在数字维度同步凝视。依次发送起始 `gameTime`（VarLong）、目标实体 ID（VarInt）、露天状态（boolean）。开始、遮挡变化和每 20 刻的同步都使用同一起始刻，结束发 `(-1,-1,false)`。目标位置使用原有实体追踪。只复用 `sky_awakened` 作为解锁标志，不保存凝视场次，重启后不续演。没有此频道的客户端不会成为目标。
- `mathmaster:solar_v2` 可选下行扩展先接收 `zenith` 再接收同场快照。字段为起始刻 VarLong、`SolarPattern` 枚举名 UTF-8（上限 16 字符）、0～40 条预警和 0～3 个升空草方块。预警依次为命中相对刻与编号两个 VarInt、落点与来向两个 Vec3（各三个 double）、半径 float、陨石标志 boolean。草方块字段为起飞相对刻与编号两个 VarInt、原中心与来向两个 Vec3。心跳和标记变化时只带距离接收者 128 格以内的地点。起始刻不匹配时丢弃快照，`zenith` 结束包清理扩展。
- 仅有 `zenith` 或旧 `solar` 的目标触发普通凝视。旧观察端只收到原凝视，未协商太阳扩展的玩家不受陨石伤害、光束攻击或多日低重力。重力系数、预警和上吸名单只在内存中存在。日冕碎片使用 `mathmaster:corona_shard`，力量与缓降沿用原版生物效果存储。
- `mathmaster:crimson_moon_v1` 独立可选下行，仅含绯红之月起始 `gameTime`（VarLong），负数结束。开场、登录、换维、重生和每 20 刻发送原始时钟。旧客户端不触发、不接收此天象，不受红月污染和重力变化，仍可获得地表短增益。天象、重力和暴露来源不落盘，重启不续演。污染值、外来药效与短增益沿用原有存储，不新增存档字段。
- `mathmaster:moon_mirror_v1` 独立可选下行，依次发送开场与接收者个人起始 `gameTime`（两个 VarLong）。个人起始为负表示仅观演，开场为负表示整场结束。开场、个人重置和退出时同步，每 20 刻校准。皮肤、动作和物品不经此频道传输。个人进度与移速修饰符仅驻留内存，重启后不续演。已有的 `mathmaster:fitting_mannequin` 仅在延迟行动期间保存可选整型 `MirrorDelay`（0～60 刻），缺失按零读取。
- `mathmaster:sole_moon_v1` 独立可选下行，格式为单个起始 `gameTime`（VarLong）。开始与每 20 刻发相同的起始刻，负数结束。只有支持该频道的客户端收到本场时钟，不复用月落或太阳频道。副月和音效不产生独立同步数据，不保存演出进度，重启后不续演。
- `mathmaster:lunar_v1` 独立可选下行，只发送月落起始 `gameTime`（VarLong）。开场和每 20 刻下发同一起始刻，负数表示结束。晚加入按当前进度播放。月落时钟、重力与光潮仅驻留内存，重启后不续演，夜视与速度沿用原版效果存储。无此频道的玩家不触发月落、不收月落包、不改变自身重力，仍可获得地表增益。
- 数字维度区块附件 `mathmaster:solar_build_mask` 用整型低 16 位记录 Y≥72 的玩家放置行为。每位对应区块内 4×4 格的一片区域，位序为 `(localZ >> 2) * 4 + (localX >> 2)`。没有附件时按零读取。保护标记不会因拆除而删除。旧区块依据自然高度、下层材质、结构和周围方块额外筛选。三日吸走表层后直接保存真实地形，重载后不回填、不重复吸取。

## 分形叠城

- 数字维度的 `mathmaster_city_husks` 保留 `Residents` 的 UUID、归属城市和最后区块索引。`Encounters` 按城市原点保存 `City`、固定箱坐标数组 `Opened`、`Defeated`、`Health`、空城起始刻 `EmptySince`、当前事件实体 `Resident`、首选或当前目标 `Focus`、最近开箱者 `Latest` 和锁定结束刻 `LockedUntil`。坐标用 BlockPos 长整数，时间按游戏刻。旧存档没有该列表时从零计数。
- [城骸阶段](../digital-dimension/fractal-city/city-husk.md)按本城 `Opened` 的有效去重箱位数恢复。第 9～18 箱恢复游荡，第 19 箱起才读取追猎目标与锁定时间。击杀和成功显影共用 `Defeated` 记录永久解除，解除后仍累计 `Opened`。第 19 箱起用固定箱位减去已计数箱位得到淡金色标记，已有 19～24 箱进度的城市回城即显示。演出和观众保护不写入存档。
- 原固定箱首次清空战利品表时，在方块实体持久数据中以 `mathmaster:city_husk_chest` 记下原位置。漏斗先取物后仍能识别原箱。更新前已失去战利品表且没有标记的箱子无法可靠区分玩家替换箱，不补计。
- 城骸保留 `HomeCity`，开箱事件个体另存 `SummonedByCity` 与 `WakeStart`，缺少标记的手动个体保持原行为。重载时按事件 UUID 校验，已沉睡或已解除的旧实体不恢复。聚合、追猎咆哮和归零的起始游戏刻随实体同步。追猎咆哮未结束时保存 `HuntStart`。直冲、破墙、横扫、震地和重组的冷却分别保存为 `RushReadyAt`、`BreachReadyAt`、`SweepReadyAt`、`QuakeReadyAt` 和 `ReassemblyReadyAt`，均为到期游戏刻，缺失即就绪。截路与重组共用冷却。攻击和移动的中间帧不恢复，重新载入后须重新起手。
- 可选下行 `mathmaster:city_husk_cue` 传输城中心 BlockPos 和阶段 VarInt（3、6、8 预警，9 开始聚合，10 聚合结束嘶吼，19 追猎咆哮）。阶段编号独立于箱数。
- 可选下行 `mathmaster:city_hunt_state` 依次为城市原点 BlockPos、追猎标志 Boolean、至多 11 个剩余箱位（VarInt 长度和 BlockPos）。音乐和标记共用本城状态，无需客户端追踪到城骸实体。只支持 5 个位置的旧测试客户端需要与服务端同步更新。
- 可选下行 `mathmaster:city_husk_finale` 依次为城市原点 BlockPos、演出位置 Vec3、朝向 Float 和首帧游戏刻 VarLong。镜头演出从成功显影后第 28 刻开始，持续 120 刻。起始刻为负数时结束观演。仅支持此频道的同城参与者会收到演出并享受观演保护。

- 旧日合影使用双向频道 `mathmaster:photo_action`，版本 `1`。动作按 VarInt 枚举编码，0 请求抛物线、1 请求切线并附水平朝向 Float、2 结束切线移动。移动位置仍走原版移动包。服务端拒绝时用原版传送校正位置，再回送被拒的动作，切线朝向填零。跳跃轨迹、空中次数、冲撞和免伤仅在当前角色会话内有效。

- 新放置的 [固定箱与小店货箱](../digital-dimension/fractal-city/fractal-city-chests.md) 使用原版 `LootTable` 和 `LootTableSeed`。模板 ID、旋转、旧区块与已有库存保持不变。固定箱表首次开箱或读取物品栏后消失，黑翳残片不读取物品栏。
- 受闪光影响的实体保存 `mathmaster:camera_flash_at`（Long，命中时的游戏刻）。城骸精准闪光期间额外保存布尔值 `PrecisionFlash`。读档后从命中刻推算普通 40 刻或精准 120 刻的剩余时间，两者共用从命中刻起的 600 刻免疫窗口。缺少该标记按普通闪光处理。相机沿用原版耐久组件。
- 人偶关节静止计时和黑翳残片探测仅在当前会话有效。可选客户端包 `mathmaster:city_chest_scan` 依次为剩余刻数 VarInt、至多 30 个位置的列表（VarInt 长度和 BlockPos）。仅向使用者发送，目标变化时替换列表，空列表清除标记。

## 绯霞花谷

`mathmaster_fairy_valley_phases` 保留 `unveiled`、`restored` 与 `FlowerLocks`。旧存档中超过两株的区域按 UUID 顺序保留两条锁定，其余小花实体在区块加载时恢复为普通形态。实体 `BossForm` 和 `BossRegion` 保持原义。`MissedFlowerHits` 以区域和 UUID 保存普通小花首次受击未翻面的结果，切换形态时清空。`EmptyValleyRolls` 保存下一次检定的世界刻和失败次数，`RestoringValleys` 保存恢复完成的世界刻。旧版 `PlayerDefeatedRegions` 中的待处理击败结果在无 Boss 锁定时开始恢复。普通小花的旧记录 `FlowerResidents` 和 `SurveyedFlowerRegions` 可忽略。区域快照与相位包编码保持不变，可选下行 `mathmaster:fairy_valley_recovery` 使用单个 VarInt 表示恢复剩余刻。入口 `dimension/FairyValleyPhases`，玩法见 [花谷的翻面与恢复](../digital-dimension/fairy-valley/README.md#花谷的翻面与恢复)。

## 考拉兹之森

- 新中央树屋起点取 `collatz_treehouse/v3/`。保留旧起点保存的 `v1/`、`v2/` 分片。四个奖励箱使用原版箱子存档和战利品表，不向旧树屋补箱。已有的罗素集合仍按开包时的 `rewards/russell_set` 抽取。[内容及玩法](../digital-dimension/collatz-forest/forest-loot.md)。
- 断链、追击和快捷栏动画只在当前会话中存在。以下可选频道均为版本 `1`。服务端决定锚点、牵引速度、追击对象与伤害。
- `mathmaster:q_chain` 下行依次为玩家和目标实体编号 VarInt（方块或未命中时目标为 −1）、锚点 Vec3（实体取相对偏移，其他取世界坐标）、起始刻 VarLong、飞行刻数 VarInt、副手 Boolean 和阶段枚举 VarInt（甩出、挂住、收回）。`mathmaster:q_chain_release` 上行仅含起始刻 VarLong，必须匹配发送者本次甩链。
- `mathmaster:tenth_slot` 下行依次为玩家和目标实体编号 VarInt、第一击武器 ItemStack、动作 Byte（剑 0、斧 1、重锤 2、三叉戟 3）、起点 Vec3、朝向 Float 和触发刻 VarLong。
- `mathmaster:tenth_slot_hint` 仅向佩戴者下发首击武器（可空 ItemStack）与服务端游戏刻 VarLong。空栈提前撤下提示，正常到期由客户端计时，追击成功时沿用 `tenth_slot` 替换提示。未注册提示频道的客户端仍可触发追击。

## 实体与祭坛

- `mathmaster:steve` 追加 long `StevePearlRefillAt`，表示下一颗末影珍珠补齐的世界刻。旧存档无键时，二阶段加载后有一颗可用。持有珍珠起手时仍保存原武器。正在投出的 `mathmaster:steve_thrown_pearl` 和落地连招均为临时状态，重载不恢复。实体同步沿用剑招计时，投珠和连招使用追加编号 7 和 8。

- Steve 的风爆重锤为临时主手装备，持锤时保存原武器，连砸状态不写入存档。实体同步追加下坠俯身标记，剑招计时追加重锤动画编号 9。
- Steve 的 `SteveWindChargeReadyAt` 和 `SteveCobwebReadyAt` 是 long 类型的绝对世界刻，缺失时可直接使用，读档时最多保留 400、300 刻。脱身投珠沿用 `StevePearlRefillAt`。持风弹、蛛网或掩体时主手保存原剑，读档不恢复动作。客户端用 `TACTICAL_START` 和主手物品识别起手。
- 临时方块 `mathmaster:steve_cobweb` 与 `mathmaster:steve_cover`（`shade=0/1/2` 对应红、紫、蓝）无物品形态。到期清除由区块中保存的计划刻负责，无需 Steve 存活。普通考拉兹木板的 ID 和寿命不变。
- 数字5沿用`mathmaster:five`、50×3战斗箱、生命与原版位置保存，无新增自定义NBT/实体数据/网络负载。读取旧位置后在首次tick重建XYZ静止锚点、统一NoGravity=true；背面由旧内部高度调整为Y＋3，不搬移旧实体或玩家。地面AI寻路仅在当前PathfindingContext关联活实体背面，无新增方块/注册ID/存档状态，不修改共享方块寻路缓存；移除即失效，重载按原位置重新识别。旧模型/纹理源保留，新材质独立路径；细则见[数字5](../end/five.md)。
- 梦境固定数字5保留UUID`efe4c8fb-c4e0-3d6b-be5d-a354d5c6ae48`，由原版UUID/Pos/Rotation/Health/PersistenceRequired保存/同步，原点（27，−2，0）/北向；不增加自定义字段或SavedData。只对梦境内该UUID固定坐标/旋转，既有固定体加载后归位到当前坐标，其他旧数字5原位置/朝向约定保持；所有数字5免伤并禁止距离/和平消失。实体数据恢复后再检查生成，避免覆盖旧实体；不清理手动生成的其他数字5。入口`dimension/ZenosDreamFive`、`entity/FiveEntity/FiveBackSurface`。

代数受刑者与几何持有者仅追加共同Compound `MathMasterBossCombat`：int `IdleTicks` 限幅0～1219、boolean `Engaged`。旧键缺失回退0/false；保存的是已加载实体的脱战计时，不是绝对世界时间，卸载/关服/NoAI不推进，不补算离线回血。回血保留原生命/最大生命与阶段锁存；技能目标引用不保存。入口 `entity/BossCombat.java`，两实体的add/readAdditionalSaveData；无新增同步字段、自定义负载或旧编码变动。

数字4复用 `MathMasterBossCombat`，其 `IdleTicks` 限幅0～600。旧存档缺键时从0计时，形态仍由原 `MathMasterArmedForm` 读取。入口 `entity/FourEntity.java` 的 add/readAdditionalSaveData。

- N祭坛保存血祭计数、轮次、已计死亡UUID；旧无方块实体祭坛在已加载区块补齐，不强制加载。正常献祭三类冷却只在本次服务器运行内保存，重启清空。详见 [N祭坛](../overworld/n-altar.md)，入口 `block/entity/NAltarBlockEntity.java`、`ritual/NAltarOfferings.java`。
- 几何祭坛卸载暂停并保存仪式计时，取消返还原核心组件。几何持有者重载保留二阶段，清临时施法/技能池历史，不重播渐变。详见 [祭坛](../overworld/geometry-altar.md)、[Boss](../overworld/geometry-holder.md)。
- 骷髅恶魔位置、装备沿用原版保存，仅旧模型移动0/护甲0成对占位迁移为当前值，保留血量、位置、弓组件与其他定制属性。独立箭沿用AbstractArrow保存并保留固定伤害，避免射手消失或重载后伤害变化。入口 `entity/SkeletonDemonEntity.java`、`entity/SkeletonDemonArrow.java`；详见 [专题](../nether/skeleton-demon.md)。
- 代数受刑者位置/血量/标志沿用原版保存，追加 `AlgebraEntrancePlayed/AlgebraRoarRemaining/AlgebraRoarAffected`，只保存独立吼叫演出剩余进度及本轮已结算UUID；已完成/旧静态存档不重播出场。原版实体数据追加LONG开始tick，起手/结束同步，不新增自定义网络包；飞行目标/航点/动画过渡不保存，重载按原版位置重建空闲锚点，不叠加高度偏移；移动属性/原版标志不作迁移，详细字段与新生成/重载区分见Boss专题。Z祭坛仅增加facing/part方块状态，无方块实体、额外NBT或网络负载。详见 [Boss](../nether/algebra-condemned.md)、[Z祭坛](../nether/z-altar.md)。
