# 被关住的少女

独立场景NPC，实体 `mathmaster:captive_girl`，刷怪蛋 `mathmaster:captive_girl_spawn_egg`。外观为浅粉长发、破旧粉色外套、米白衬衣、深色短裤、浅色袜子和棕靴。原生Alex细手臂玩家模型及标准64×64皮肤，不使用玩家账户、联网皮肤或额外模型库。

## 当前规则

- 默认生命20点、基础护甲0、移动属性0；身体箱0.6×1.8格、眼高1.62格。
- 唯一AI为原生 `LookAtPlayerGoal`：8格范围、每次允许启动，注视附近合规玩家；沿用原生视线、头部转动和目标维持规则。没有寻路游走、跟随、逃跑、攻击或报复目标；直接近战入口也返回false。
- 保留原生重力、碰撞、推动、击退和伤害，可被杀死；没有新增免伤、火焰免疫或恢复能力。
- 放置后持久保存，玩家远离及和平难度不清除；生命、位置、名称、NoAI等沿用原版存档，没有新增自定义NBT、同步字段或负载。原生 `/summon` 空NBT同样不会启用远距消失。
- 右键主手交互时，仅向该玩家的聊天栏发送一条 `Please 救救 me`，中英文混用、大小写和空格固定，不加前缀、不按语言翻译；服务端发送，客户端成功消费交互，避免主副手重复。可重复点击，无额外冷却或物品消耗；空手及普通持物均可，命名牌等原生优先交互仍先处理，旁观与死亡实体不回应。
- 服务端永久记录每名玩家是否击杀过少女，供[数字4召唤分身](../end/four.md#一阶段召唤分身)读取。规则与存储见下节。
- 不拾取装备、默认无物品掉落及经验。不加入交易、解救、剧情分支、交互界面或环境随机刷怪。
- 刷怪蛋位于主体创造页与搜索页。模板牢笼中的少女随下界[代数刑场](substitution-scaffold.md)自然生成，位置/实体数据保留；沿用现有Z祭坛行为。

```mcfunction
/summon mathmaster:captive_girl ~ ~ ~
/give @s mathmaster:captive_girl_spawn_egg
```

不要加 `NoAI:1b` 作为普通放置条件，否则原版会一起关闭注视行为。

## 玩家击杀记录

- 在 `CaptiveGirlEntity#die` 完成原版死亡处理后，只有实体从未确认死亡变为 `dead=true` 时才记录；原生 `LivingDeathEvent` 或伤害被取消不写入，重复死亡回调不再次归属。
- 使用原版 `getKillCredit()`，只为其返回的 `ServerPlayer` 记录，不给附近玩家或所有参战玩家统一标记。包括玩家近战、玩家弹丸及原版仍归属该玩家的后续环境死亡；纯环境死亡、其他生物击杀且没有玩家归属、普通移除不记录。沿用原版的玩家/驯服生物击杀归属，不另行追溯机关、建筑或过期攻击。
- 附件ID `mathmaster:killed_captive_girl`，类型boolean，默认false；确认击杀后仅写true，不计次数、不自动清除。随玩家UUID对应的原版玩家数据持久保存，死亡重生、换维度、离线重登和服务器重启保留，`doMobLoot=false` 不影响记录。
- 缺少该附件的旧玩家数据默认false，从接入后开始记录；不根据旧统计回填历史。附件仅服务端保存，`copyOnDeath`，无客户端同步、网络负载、进度或消息。
- `FourSummon` 通过 `player.getData(ModAttachments.KILLED_CAPTIVE_GIRL)` 读取记录，注册在 `init/ModAttachments.java`，仅供模组内部使用。

## 资源与入口

- 实体求助/击杀记录入口 `entity/CaptiveGirlEntity.java#mobInteract/die`，注册 `init/ModEntities.java#CAPTIVE_GIRL/registerAttributes`。
- 渲染 `client/entity/CaptiveGirlRenderer.java`，使用 `CaptiveGirlModel`，复用 `PlayerModel.createMesh(...,true)` 与原版PlayerRenderer的0.9375缩放，皮肤外层按原版模型绘制；客户端注册在 `MathMasterClient`。
- 生产皮肤 `assets/mathmaster/textures/entity/captive_girl.png`；无额外披风或衣物几何；头部仅补6个原生发束长方体，均作为head子部件随头转动，身体和细手臂沿用原版几何。
- 64×64 皮肤的深色眉眼轮廓相连、错落。厚刘海与侧发由帽子外层和少量原生发束表现，头部纹理限于图集上方 16 行。
- `client/entity/CaptiveGirlModel.java#createBodyLayer` 从原版细臂PlayerModel构建，保留全部身体/衣物外层/头部原方块，仅在head下添加左右侧发、两个发梢、右侧发束与左后发束。所有发束UV只取头部区域；客户端在 `MathMasterClient#onRegisterEntityLayers` 注册，不改变身体箱、属性、实体数据或网络。
- 刷怪蛋 `init/ModItems.java#CAPTIVE_GIRL_SPAWN_EGG`、`init/ModCreativeTabs.java`、`models/item/captive_girl_spawn_egg.json`；空掉落表 `data/mathmaster/loot_table/entities/captive_girl.json`。

检查各方向的脸部、头顶、发束与靴子，尤其注意转头时外层和模型是否穿插。行为检查包括牢笼内注视、右键求助、多人击杀归属和重登后的记录。
