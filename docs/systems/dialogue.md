# Galgame 对话

在数学殿堂右键王座上的 4 开启正式对话。关闭后可右键重开。客户端命令 `/mathmasterdialogue preview` 浏览同一套台词和分支，可关闭后恢复预览位置；`/mathmasterdialogue restart` 重新读取资源并从开头预览。预览只展示台词。

## 脚本

- 入口 `DialogueScript.load(ResourceManager, ResourceLocation)`。数字 4 使用 `mathmaster:four_challenge`，文件为 `assets/mathmaster/dialogue/four_challenge.json`，格式版本为 1。标题、说话人、对白和选项引用语言键，`$player` 用玩家的实际显示名。
- `actors` 可注册 `image`、`player`、`entity`。图片填写 PNG 资源和原图宽高，可选 `u`、`v`、`region_width`、`region_height` 裁切。数字 4 的对白使用半身立绘，玩家对白用加宽的上半身预览框。通用 `entity` 演员在界面内创建预览模型。
- `nodes` 由 `start` 起步。普通节点使用 `next` 或最多四个 `choices`。分支可指向同一个后续节点；空目标结束。普通对白分页后才显示选项。用 `presentation: "title"` 或 `"image"` 播放过场，可设 `duration`（tick）控制单页过场的自动推进。

## 接入

`client/dialogue/DialogueScreen` 接收脚本、起始节点、选项回调和关闭回调。界面管理分页与显示，回调提交当前节点及选择序号，调用方确认后用 `showNode` 更新界面。正式会话由 `FourHallChallenge` 验证守卫、玩家、会话令牌、节点、序号和距离。开战时由服务端一次扣除一枚徽记，先有效提交的玩家成为目标。走远、关闭界面或守卫离开时结束会话。

`DialogueScreen` 使用实际 GUI 坐标布置按钮与演员裁切区域。在 Minecraft 1.21.1 中，`Screen.render` 会调用 `renderBackground`。这里覆盖该方法，避免对已绘制的全屏遮罩、演员和对白重复模糊。按钮最后绘制，文字禁用阴影。测试时覆盖 GUI 缩放 4、分页、两个选项汇合、预览关闭与恢复、演员裁切和按钮命中。
