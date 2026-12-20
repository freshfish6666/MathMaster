# 芝诺之梦建造与挖掘惩罚

MC1.21.1 / NeoForge构建及最低21.1.248 / Java21。

芝诺之梦内存活生存/冒险玩家，每次成功使用方块物品放置，或成功主动挖掘破坏方块，额外增加5点数字化污染，并向本人聊天框发送对应中英文提示。创造、旁观、其他维度及非玩家世界编辑不触发。冒险模式仍须满足原版CAN_PLACE_ON/CAN_BREAK权限；不提供额外放置/挖掘权限。

以一次操作计罚，床/门等多格放置和挖掉门后另一半自动消失都只结算一次；同tick多次独立成功操作逐次结算，不加冷却、不按tick合并。空挥、破坏空气、无权限操作、最终取消的放置/挖掘不加污染、不发惩罚聊天。方块活化移动、爆炸、结构生成、reset恢复及命令改块不属于本规则的主动玩家事务。

放置包裹当前21.1.248的CommonHooks.onPlaceItemIntoWorld事务：记录EntityPlaceEvent（包括EntityMultiPlaceEvent），等所有监听器、取消/回滚、物品扣除及最终结果处理完成后，一次性确认。只针对BlockItem，工具交互/水桶使用不冒充方块物品放置。挖掘包裹ServerPlayerGameMode.destroyBlock，记录内部removeBlock的真实结果，整个操作成功返回后结算；不以destroyBlock的返回true单独推断方块实际消失。ThreadLocal作用域finally清理并支持嵌套，不写入玩家NBT。

污染沿用DigitalPollutionManager.add，灵虚套装不减少直接5点费用；原加法单位元护盾仍可抵消整次增加。聊天表示本次行为的5点惩罚，护盾触发仍用原提示。污染上限默认为 100，吸收 4 的力量后为 150、实际死亡后清零、致死被取消/跨维度保护后的等待重试均沿用原规则。聊天先于加污染发送，确保致死操作仍有提示；梦境内正常死亡保留物品/装备/经验。污染末地石原有生存挖掘概率+1规则独立保留，可与本惩罚叠加。

入口（相对src/main/java/com/freshfish/mathmaster/）：`dimension/ZenosDreamBuildingPenalty`、`mixin/DreamBuildingBreakMixin/DreamBuildingPlaceMixin`；注册仅追加Mixin及原双语语言文件的两个聊天键，无新负载、附件或存档字段。测试时核对多格放置仅计罚一次、撤销操作不计罚，以及护盾与致死提示的顺序。
