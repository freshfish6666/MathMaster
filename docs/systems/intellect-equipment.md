# 智识、数学书与装备

## 智识与经验

基础智识初始为30～50，上限200，服务端权威。累计经验使用long：设n=IQ−30，达到该IQ需要累计经验n(n+19)/2，下一级经验为IQ−20。持久化键为total_experience；旧iq（或level）与experience换算为累计值，再限制到合法范围。同步使用一个VarLong。入口 `intelligence/IntelligenceData.java`。

有效IQ为 `min(200, 基础IQ+5×心流等级+学士帽10)`，只用于有效属性，不改变永久成长上限。书籍授予经验的智识上限为 `10×难度+50`，洞悉为目标智识+30；达到该上限仍可积累到进入下一级之前的最后一点，超过上限不再接受该来源经验。入口 `intelligence/IntelligenceManager.java`、`menu/BookshelfQuizMenu.java`、`intellect/InsightResultManager.java`。

书籍每题答对经验=难度；洞悉经验为floor(目标智识×正确数/题数)，零题为0，最终仍受对应智识成长上限截断。

答对五档数学书题目分别净化 1、2、3、5、10 点数字污染。每名玩家每个 Minecraft 日共 50 点，按实际净化量扣除，独立于智识上限和物品奖励。详见[答题与饮食净化](digital-pollution.md#答题与饮食净化)。

五本书难度1/5/10/20/30，题库48/81/196/250/36，共611题；洞悉617题，合计1228题。中英文共用稳定题目ID、答案索引与进度，普通与洞悉备用题目ID生成规则不同，不自行统一。格式与抽题权重见 [题库](quiz-banks.md)。

普通书架六方向相邻雕纹书架启动答题；手持书右击统一手册，讲台可放书、取出与替换。奖励区间允许重叠，最高档每玩家每Minecraft日10次，超限仍得经验/进度。入口 `quiz/QuizLauncher.java`、`event/BookshelfInteractionHandler.java`、`item/MathBookItem.java`、`reward/RewardManager.java`、`reward/HighestTierRewardLimit.java`。

## 洞悉

智识之镜沿用物品ID `mathmaster:lingxu_mirror`。主手对有智识生物长按，多题全部答对才记成功种类，重复同种不新增；关闭或退出只结算一次。对空气或方块持续2秒自我洞悉，不增加成功种类。生物定义与门槛服务端权威，`entity_intellect` 支持required_mod和reload。入口 `item/LingxuMirrorItem.java`、`event/InsightMirrorInteractionHandler.java`、`intellect/EntityIntellectManager.java`、`intellect/InsightResultManager.java`。

## 装备与栏位

所有MathMaster饰品按物品ID同种最多1件，不同种可同时佩戴；功能/外观/扩展槽均计数。旧重复件完整取下返还背包，满包持久暂存；规则与共同入口见 [代数之环](../equipment/algebra-ring.md)。

灵虚五工具总基础攻击为对应下界合金+2：剑10、镐8、斧12、锹8.5、锄3，均含玩家基础1点；攻速、耐久与挖掘等保持现有实现。每手工具、每件护甲各一级心流，全套另一级；每级+5有效IQ，学士帽+10。每满5级心流产生一级精神暴走，不降级较强外来效果。入口 `event/FlowEffectHandler.java`、`init/ModItems.java`。

完整灵虚四件套使有效污染效果等级−1，最低0；穿脱即时重算，不清空污染、不减直接污染费用。数字污染计量仪戴trinkets，遍历全部有效饰品栏；默认trinkets为3格，原栏位ID和装备保存保持。数理之戒仅创造、戴ring，免冷却但不免费用。棱镜规则见 [专题](../equipment/geometric-prism.md)。

[素纹护甲](../digital-dimension/prime-armor.md)每件提供2级心流，全套额外2级，并将世界污染等级降低3级。

反证之盾仅副手生效，素锭盾牌配方、168耐久；近战有效命中按有效智识充能，满300右键开启1秒免伤，期间暂停充能、首次合规正面攻击分档反伤并冷却5秒，空放返还150点。未满充能时普通格挡。规则与入口见 [反证之盾](../equipment/refutation-shield.md)。

创造页顺序为公理、主体、方块，旧 `mathmaster_notes` 与 `mathmaster` 注册ID保持。公理页提供1～5级原始笔记及各公理最高合法等级；三色树木与木材在方块页，数字刷怪蛋5/6/7/8/9顺序保持。入口 `init/ModCreativeTabs.java`。智识、手册、洞悉和公理归入[成就树](advancements.md)的「数学大师」页签。

文中Java路径均相对 `src/main/java/com/freshfish/mathmaster/`。
