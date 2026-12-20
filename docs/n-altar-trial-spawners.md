# N祭坛遗迹试炼刷怪笼（Minecraft 1.21.1）

四个刷怪笼分别为僵尸、骷髅、数字9、数字8，每个总共5只、同时最多1只；多人不增加数量。生成半径3格、生成间隔40 tick、玩家检测半径14格、完成后冷却36000 tick（30分钟）。完成奖励列表为空，怪物自身掉落保留。普通配置会被1.21.1方块实体继承为不祥配置，两种模式都保持上述数量与无完成奖励；不祥转换仍可能重置本轮，这是原版机制。

## 遗迹刷怪笼配置

四条 `give` 指令描述遗迹使用的完整方块实体配置。指令长度超过聊天输入上限，具备权限的管理员可通过命令方块取得对应物品。

普通创造栏刷怪笼没有这些参数。配置后使用刷怪蛋更改怪物种类会改变试炼内容。

## 僵尸

```mcfunction
give @p minecraft:trial_spawner[block_entity_data={id:"minecraft:trial_spawner",normal_config:{spawn_range:3,total_mobs:5.0f,simultaneous_mobs:1.0f,total_mobs_added_per_player:0.0f,simultaneous_mobs_added_per_player:0.0f,ticks_between_spawn:40,spawn_potentials:[{weight:1,data:{entity:{id:"minecraft:zombie"}}}],loot_tables_to_eject:[]},required_player_range:14,target_cooldown_length:36000}] 1
```

## 骷髅

```mcfunction
give @p minecraft:trial_spawner[block_entity_data={id:"minecraft:trial_spawner",normal_config:{spawn_range:3,total_mobs:5.0f,simultaneous_mobs:1.0f,total_mobs_added_per_player:0.0f,simultaneous_mobs_added_per_player:0.0f,ticks_between_spawn:40,spawn_potentials:[{weight:1,data:{entity:{id:"minecraft:skeleton"}}}],loot_tables_to_eject:[]},required_player_range:14,target_cooldown_length:36000}] 1
```

## 数字9

```mcfunction
give @p minecraft:trial_spawner[block_entity_data={id:"minecraft:trial_spawner",normal_config:{spawn_range:3,total_mobs:5.0f,simultaneous_mobs:1.0f,total_mobs_added_per_player:0.0f,simultaneous_mobs_added_per_player:0.0f,ticks_between_spawn:40,spawn_potentials:[{weight:1,data:{entity:{id:"mathmaster:nine"}}}],loot_tables_to_eject:[]},required_player_range:14,target_cooldown_length:36000}] 1
```

## 数字8

```mcfunction
give @p minecraft:trial_spawner[block_entity_data={id:"minecraft:trial_spawner",normal_config:{spawn_range:3,total_mobs:5.0f,simultaneous_mobs:1.0f,total_mobs_added_per_player:0.0f,simultaneous_mobs_added_per_player:0.0f,ticks_between_spawn:40,spawn_potentials:[{weight:1,data:{entity:{id:"mathmaster:eight"}}}],loot_tables_to_eject:[]},required_player_range:14,target_cooldown_length:36000}] 1
```

## 布局、保存与触发条件

- 四个检测范围共同覆盖入口。玩家与生成点均需要刷怪笼视线，实心墙会阻挡检测。生成点还需足够空间，四组生成区域应尽量错开。
- 数字8至少预留其完整身体所需空间。试炼生成数字8/9不要求皮亚诺公理和低光照；主世界与非和平难度限制仍保留，自然生成条件不变。
- N祭坛下方放灵虚块才能计数，先准备底座再进入战斗。场地和怪物死亡位置须处于祭坛下半中心的10格球形范围内。皮亚诺等额外生成的合格怪物死亡同样计入20次。
- 创造和旁观玩家不触发试炼。方块实体配置、试炼完成和冷却状态都会随结构保存，初始模板应保留未触发状态。
- 生存模式下需要非和平难度和 `doMobSpawning=true`。重新放置带配置的刷怪笼或加载未触发模板可以重置试炼。血祭由祭坛下方的灵虚底座单独控制，重放底座才会重新开始，刷怪笼结束不会重开血祭。
- `mathmaster-server.toml` 的 `[n_altar]` 下，`required_offerings` 默认为 20。已有世界旧值 15 不自动迁移，实际门槛以该世界加载的服务端配置为准。

四个笼子固定生成20只不代表祭坛只接受这20只；额外怪物贡献可让祭坛提前完成。刷怪笼完成奖励关闭不影响N祭坛的奖励箱或怪物自身掉落。
