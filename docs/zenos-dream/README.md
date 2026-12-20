# 芝诺之梦

适用MC1.21.1 / NeoForge21.1.248 / Java21。维度、群系、维度类型和客户端效果各自在对应注册表使用`mathmaster:zenos_dream`，中文“芝诺之梦”、英文“Zeno's Dream”。

## 专题入口

- [梦境陀螺](dream-top.md) · 空床交互、入场与物品资源
- [固定数字5](../end/five.md#梦境固定数字5与免伤) · 固定体位置、UUID、恢复与背部承载
- [五波遭遇战](zenos-dream-encounter.md) · 人数公式、生成与清场、持久化和前四波音乐
- [三段跑酷](zenos-dream-parkour.md) · 模板、拼接、存档点、悖论集合与天气音乐
- [黑雾追逐](zenos-dream-black-fog.md) · 进度、伤害、视觉与同步
- [建造惩罚](zenos-dream-building.md) · 放置和挖掘的污染规则
- [管理员重置](zenos-dream-reset.md) · 退出、奖励重置和区块世代恢复

## 世界与入场

多人共享持久世界，目录`dimensions/mathmaster/zenos_dream/`；不按玩家建副本、不因进出/重启重置。原生flat生成器从Y=-64开始先生成46层空气，再生成15层`mathmaster:digitally_polluted_water`，污染水只占Y=-18～-4（两端包含），Y≤-19为下方空域；最高水块仍为-4。水平随区块生成延伸，无人工限定矩形。空structure_overrides、features=false、lakes=false；专用群系无地物、雕刻器或任何自然生物生成项。没有其他自然地形、矿物、植被或结构；固定数字5由独立服务放置，不依赖自然刷怪。

数字5固定于（27，−2，0），头朝−Z，背面Y=1；共有一个保留UUID的固定体，出生区块正常加载并恢复实体数据后保证存在，不强制加载远区块。完全免伤，不因离远或和平消失，原生存档支持卸载/重启恢复且防重复；详见[数字5](../end/five.md)。背部中心脚点（27，1，0）为第二存档点，靠近激活；五波混合遭遇战见[遭遇战专题](zenos-dream-encounter.md)。

污染水由生成器直接创建，区块加载时不逐块补水或发送更新。入场只准备原点平台。旧世界保留已有水层、已保存的生成器和原维度目录。旧区块补水附件仍注册以兼容存档，不再读写补水标记。

`ZenosDreamWater`保存TOP=-4、DEPTH=15、BOTTOM=-18。`DreamWaterBoundaryMixin`在原生FlowingFluid.canSpreadTo拒绝本维度污染水源/流动两种变体向Y<-18扩散；水层内流动正常，污染水在其他维度及原版水在梦境均不受影响。无隐形地板；实体可穿过水层底部继续下坠，沿用原虚空伤害与梦境死亡保留规则。手动命令/放桶放置方块不由该流动判断拦截。水接触仍使用本维度环境等级5。

## 区块视距

梦境常规玩家区块追踪和发送上限为 7 区块，实际取服务器视距、玩家请求视距与 7 三者中的最小值，原生最低为 2 区块。`DimensionChunkViewMixin` 在维度创建和服务器修改视距时应用上限。`DimensionViewDistance` 在进出、登录和重生时发送原版缓存半径包，离开时恢复目的维度的视距。`DimensionViewRefreshMixin` 在全局视距广播后同步受限维度的视距。常规天空雾为 80 格，遭遇战完成后为 72 格。模拟距离、强制加载票据和生成所需邻区各自适用原有规则。

构建高度Y=-64～319，logical_height=384，坐标比例1。原点入口平台为Y=0、X/Z各−2～2的5×5单层：中心（0，0，0）基岩，其余24格黑曜石。服务端启动及入场时准备跨越原点的四个区块，只补上述范围内的空气，不清空附近、不覆盖已有建筑；已有单块基岩的世界也能补齐。被挖成空气的平台格会在下次启动或入场时补回。第一点入场脚部精确（0，1，0），第二点激活后为（27，1，0）；清零速度与摔落累计，不改游戏模式、不加飞行/悬停，普通重力与虚空死亡保留。

后续场地构造按本维度绝对方块坐标记录，坐标顺序为（X，Y，Z）；平台范围两端均包含。

fixed_time=6000；无降水、袭击。has_skylight=true、ambient_light=0.28。床/重生锚不能正常设置本维度重生点，使用时沿用原版不支持维度的行为；命令强制设置的梦境重生点也会在重生时回退主世界，避免死亡困在梦境。

## 天空

专用DimensionSpecialEffects替换完整原版天空路径，SkyType.NONE；无太阳、月亮、星星、日出光晕、原版云或低Y黑色地平面。32段×16层完整球面，512个四边形、半径16、相机居中；使用原生POSITION_COLOR，不引入新纹理或屏幕模糊。

遭遇战完成前，顶部`#A6A4D3`、水平远雾`#B6CED6`、下方`#8B91BA`，按纬度高度绝对值的0.7次幂插值。恒定环境光、不强制全亮，保留局部光照。普通空气中地形球形雾远界=min(原雾远界,80)，近界=min(12,远界×0.2)，雾色匹配水平天空；水/岩浆/细雪和失明/黑暗保留原版视野。不改变其他维度。

遭遇战确认完成后，约5秒转为暗蓝灰天空/远雾，雾远界渐变至72格，无方块光处最多降低30%亮度，四周出现无伤害的本地闪电/雷声；地图就绪后接入跑酷音乐。不改全局天气、固定时间或降水规则，晚加入/重启按既有完成状态恢复。色值、触发、间隔和资源详见[跑酷专题](zenos-dream-parkour.md#清场后的天气与音乐)。

## 污染与管理员指令

本维度生存/冒险玩家每次成功主动放置或挖掘方块，额外污染+5并在聊天提示；取消/失败、创造/旁观及非玩家改块排除，多格操作只罚一次。规则、既有护盾与挖污染末地石叠加关系见[建造惩罚专题](zenos-dream-building.md)。

默认配置追加`mathmaster:zenos_dream=5`；旧配置非空列表缺该项时仅为本维度补默认5，不重写旧配置。显式条目可覆盖（含0），重复条目取最后，空列表仍全局关闭；其他未定义维度为0。等级5接入既有污染方块/水接触，灵虚四件套仍减1；进入本身不施加效果或直接污染，公理费用和污染末地石挖掘概率保持。

管理员指令要求权限等级2；显式enter/leave由玩家本人执行，reset也可由控制台执行，无参数不再切换维度，不依赖execute上下文。普通玩家使用[梦境陀螺](dream-top.md)右键空床入场，不提供主动退出按钮或道具。

```mcfunction
/zenodream enter
/zenodream leave
/zenodream reset
```

## 返回、退出游戏与死亡

第一存档点为（0，0，0）基岩。首次玩家实际成功进入后激活；服务器启动、生成区块、传送被取消均不激活。固定数字5已加载且存活时，任意存活玩家脚点距离背部中心（27，1，0）≤5格（三维球，含边界）立即激活第二点，不要求对话、视线或游戏模式。非玩家生物、手动数字5及固定体生成本身不推进进度。第二点直接使用背部中心，不放置新的基岩；激活即为全员最新点，之后入场精确落在（27，1，0），不会因回到第一点而倒退。

所有玩家共享同一持久进度；退出、死亡、全员离线或重启不清除激活状态，不修改玩家外界床/重生锚。死亡仍在外界正常重生，并非在梦境存档点复活。[共享遭遇战](zenos-dream-encounter.md)五波完成后生成[固定三段跑酷](zenos-dream-parkour.md)：第三/四/五点基岩(53,0,0)/(99,1,0)/(148,1,0)，第三自动、四五附近2格激活；共享只前进。终点基岩(195,7,0)不是存档点，仅本人返回。首次获1个悖论集合，再通关可在返回前确认用1颗钻石兑换1个。

入场前保存每人外界维度、精确XYZ、yaw/pitch；重复进入拒绝。成功非死亡离开恢复原入场位置/朝向并清零速度/摔落累计，不搜索安全落点、不改外界地形，抵达才清记录。外部原生传送入场在EntityTravelToDimensionEvent暂存来源，确认PlayerChangedDimensionEvent后提交并校正到固定入场坐标；普通玩家主动跨维度离开被拒绝；管理员或托管出口的生还离开仍回原入场位置。托管传送有重入保护，不重复覆盖/消费记录；取消保留已有记录，不绕过其他模组保护。来源维度缺失或记录无效时回退正常外界重生点，梦境重生点回退主世界。

原生PlayerList.remove先发PlayerLoggedOutEvent，再读取当前维度、保存与移除玩家；在该事件完成生还返回，真实player.dat保存外界位置。异常中断/保护取消导致仍保存于梦境时，重登使用持久记录恢复；持续传送保护仍可否决。

梦境内死亡保留背包、快捷栏、护甲、副手、Curios佩戴槽和经验等级/总经验/经验条进度，按原版保留物品语义连同消失诅咒物品一起保留；不生成对应死亡掉落或经验球。保留正常死亡画面和外界重生流程，不按成功退出返回入场点、不自动复活；不返还之前消耗的物品、不回滚耐久或挑战进度。维度外死亡仍遵守服务器原规则。

通过`ServerPlayer.die/restoreFrom`局部Mixin包裹单次原生死亡和重生复制，在这一调用范围内令keepInventory读取为true；不写或切换全局GameRules。原生Player物品/经验判断及同步调用的Curios死亡/Clone处理共用该语义，不额外复制背包或手动回发掉落。嵌套死亡会使用各自作用域，finally恢复/清理。死亡事件最终未取消且确已死亡才保存待保留标记；取消/复活不生成待处理记录。

死亡取消/复活不清会话；死后直接退出也不当作生还返回，重登先在外界保持死亡状态，再正常重生，保留规则通过待处理标记延续至外界复制完成后消费。多人互不消费记录、不重置共享场地。

## 污染水返回

本维度常驻规则：所有存活LivingEntity（玩家及非玩家，包括无智识定义的实体）身体首次与污染水实际液面相交后锁定60个已加载服务端tick，正常20TPS为3秒。源水和流动污染水均算，普通水、其他维度不触发；所有数字5排除，掉落物/经验球/投射物不属于活实体。复用`PollutionExposure.touchesPollutedWater`，不以脚底方块或污染效果是否生效代替接触检测。

离水、再次触水均不取消或刷新已有倒计时。满60tick读取当时最新共享点，第一点脚部（0，1，0）、第二点（27，1，0），三至五点为各基岩顶部中心；倒计时中激活新点也使用新点。原生同维度传送保留朝向，脱离坐骑、清速度和摔落累计，非玩家停止旧导航；不清污染值、不回满血、不额外扣物品。成功后消费计时，下次触水重新计时；死亡不救回、不改变外界重生/物品保留流程，退出维度或玩家离线清计时。实体卸载/关服暂停剩余tick，加载后继续，不按现实时间补算。

到期返回使用原版短期POST_TELEPORT票据加载目的区块，半径参数2确保无附近玩家时也进入实体tick状态；当最新点仍为第二点且原实体数据尚未加载完成，保持到期状态逐tick等待，避免落到不存在的背面。固定体服务在第二点激活后逐tick检查，未激活仍每20tick；始终先等待原生实体加载完成，不抢生副本、不挂永久票据。检查包含实际卸载目的区块后远处生物返回，核对恢复同一只数字5的原名称且无永久强制区块。

## 保存与入口

只追加内部玩家附件`mathmaster:zenos_dream_return`，不copyOnDeath、不同步、不作为公共契约。Compound字段：string `dimension`、double `x/y/z`、float `yaw/pitch`；无记录为空Compound。缺字段/错误类型/非法ID/梦境自身来源/非有限数/坐标绝对值>30,000,000读为空；旧玩家无该附件按无记录。既有附件、物品、公理和网络字段不变。

梦境维度SavedData名`mathmaster_zenos_dream_progress`，保留boolean `first_activated`，兼容追加boolean `second_activated`，缺失各为false；读取第二点为true时同时认定第一点已激活。各点仅首次激活置脏，旧第一点进度保留；追加int `parkour_checkpoint`（0/3/4/5），第三点以后返回基岩顶部中心，读取/生成/奖励字段见[跑酷专题](zenos-dream-parkour.md)，不新增网络负载。旧区块附件`mathmaster:zenos_dream_water_filled`的Codec.BOOL注册保持，但当前规则不再使用，不迁移或删除已有值。

活实体原生persistentData追加int `mathmaster_zenos_dream_water_return_ticks`（剩余1～60），缺失为未触发，成功返回或清理时移除。只保存计时，不保存第二份实体、库存或污染状态，不修改既有附件/网络编码。

玩家原生persistentData兼容追加boolean `mathmaster_zenos_dream_death_keeps_inventory`，缺失为false，仅确认梦境死亡后置true，用于死后离线/重启/移动到外界后正确恢复物品和经验；原生复制成功后从新旧玩家清除。不保存第二份物品/经验快照，不改旧附件或网络字段。

Java路径相对`src/main/java/com/freshfish/mathmaster/`：

- `dimension/ZenosDream`：原点、入场/返回、传送事务、登录/退出、外部传送和重生。
- `dimension/ZenosDreamReturnData`、`init/ModAttachments`：持久返回记录及注册。
- `dimension/ZenosDreamProgress`：共享第一/第二存档点及准确脚点；`dimension/ZenosDreamCheckpoints`：玩家接近激活、活实体触水倒计时与返回；`dimension/ZenosDreamWater`：水层上下界常量；`mixin/DreamWaterBoundaryMixin`：梦境污染水扩散下界。
- `dimension/ZenosDreamFive`：固定数字5的加载后唯一性检查及生成；免伤/固定姿态在`entity/FiveEntity`，旋转承载在`entity/FiveBackSurface`。
- `dimension/DimensionViewDistance`、`mixin/DimensionChunkViewMixin`、`mixin/DimensionViewRefreshMixin` 处理各受限维度的区块视距和原版半径同步。
- `dimension/ZenosDreamDeath`、`mixin/ZenosDreamDeathMixin/ZenosDreamKeepRuleMixin`：单次死亡/复制的保留语义、最终事件确认和待处理标记。
- `command/ZenosDreamCommand` 管理入场、离开和全场重置。
- `client/ZenosDreamEffects/ZenosDreamSky/ZenosDreamAtmosphereController`：客户端注册、天空网格、色彩、雾、光照及清场后本地闪电；阶段同步`dimension/ZenosDreamAtmosphere`、`network/ZenosDreamAtmospherePayload`。
- `config/MathMasterConfig`、`pollution/DimensionPollutionLevels`：默认5与旧配置缺项处理。

资源相对`src/main/resources/data/mathmaster/`：`dimension/zenos_dream.json`、`dimension_type/zenos_dream.json`、`worldgen/biome/zenos_dream.json`；语言键追加至原双语文件。

## 测试要点

- 正负坐标远区块与原点四区块都要核对完整高度、15 层源水和下方空域。检查水层内流动、源水与流动水底界、外界污染水、梦境普通水及平台补齐，确保已有方块不被覆盖。
- 核对默认污染等级、旧配置、显式覆盖、全局关闭、接触与套装效果。变更服务器及客户端视距，检查 7 区块上限、半径同步及退出恢复。
- 多人测试首次入场、权限与取消、重复传送、5 格三维激活边界、共享进度不倒退、旧第一点及缺失字段恢复。检查触水后离水、再次触水、60 tick 期间更换存档点、实体卸载与重启。
- 检查死亡、取消死亡、强制设置梦境重生点、离线重登、坏 NBT 及来源维度缺失。比较背包、耐久、命名和消失诅咒组件、护甲、副手、Curios 饰品与公理匣、经验及掉落，确保外界后续死亡遵循原规则。
- 客户端核对原版日月、云和日出效果关闭，旋转相机检查天空渐变、球面接缝、雾界及水面。另查多人入场、落水返回、死亡和重登画面。

管理员全场重置、清领奖记录和分批恢复规则见[重置专题](zenos-dream-reset.md)。
