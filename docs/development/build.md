# 从源码构建和检查 MathMaster

开发环境使用 Java 21、Minecraft 1.21.1 和 NeoForge 21.1.248。版本参数见 [gradle.properties](../../gradle.properties)。开发版与已发布版可能使用相同的版本号，联机时应核对两端的 JAR。

## 构建

在仓库根目录运行 Gradle Wrapper。Windows 使用 `.\gradlew.bat build`，Linux 和 macOS 使用 `sh ./gradlew build`。首次构建需要联网。构建产物在 `build/libs/`，普通构建不会启动游戏。

Gradle 可以从公开仓库获取 Curios、JEI、Jade、Better Combat、FTB Chunks、FTB Library、MCphone 和 Touhou Little Maid 的编译依赖。编译所需的依赖不会随 JAR 分发。实际游玩时两端需要安装 Curios，其他模组可按需安装。见[联动说明](../integrations.md)。

FTB 领地检查只在安装 FTB Chunks 时启用。离线构建可用 `-Pftb_chunks_compile_jar=路径` 和 `-Pftb_library_compile_jar=路径` 分别指定两个编译用 JAR。实际启用时需同时装好 FTB Chunks 对应版本的运行依赖。

普通构建直接使用 `src/main/resources/` 的模型、建筑、声音、贴图和数据包。可编辑的[数字维度物品像素稿](../../dev-assets/digital-items/sprites16.txt)与[素纹护甲像素稿](../../dev-assets/prime-armor/silver.txt)用字符表示像素，点号表示透明，字母对应文件中的十六进制色值。

## 题库检查

在仓库根目录运行 `python tools/quiz/validate_question_translations.py`。该[检查](../../tools/quiz/validate_question_translations.py)使用 Python 3.10 或更新版本的标准库，分别校验数学书和洞悉题库的题目 ID、译文与选项结构。数学答案本身仍需校对。题库格式见[题库说明](../systems/quiz-banks.md)。

## 音乐与界面规则

下列六项检查覆盖游戏内的选曲、切换、循环、结束条件和信息框位置。它们不播放音频，也不启动客户端。使用 Java 21，在仓库根目录将某一项的源文件编译到独立目录，再运行对应的类，下面以几何持有者音乐为例。

```text
javac -encoding UTF-8 -proc:none -sourcepath src/main/java -d build/rules tools/checks/geometry-holder-music/GeometryHolderMusicCheck.java
java -cp build/rules GeometryHolderMusicCheck
```

| 规则 | 运行类 |
| --- | --- |
| [几何持有者音乐](../../tools/checks/geometry-holder-music/GeometryHolderMusicCheck.java) | `GeometryHolderMusicCheck` |
| [代数受刑者音乐](../../tools/checks/algebra-condemned-music/AlgebraCondemnedMusicCheck.java) | `AlgebraCondemnedMusicCheck` |
| [N 祭坛音乐](../../tools/checks/n-altar-music/NAltarMusicSequenceCheck.java) | `NAltarMusicSequenceCheck` |
| [数字维度音乐](../../tools/checks/fairy-valley-music/FairyValleyMusicCheck.java) | `com.freshfish.mathmaster.client.FairyValleyMusicCheck` |
| [梦境遭遇战音乐](../../tools/checks/dream-encounter-music/DreamMusicCheck.java) | `com.freshfish.mathmaster.ritual.DreamMusicCheck` |
| [Boss 信息框避让](../../tools/checks/geometry-holder-bar/BossTooltipLayoutCheck.java) | `BossTooltipLayoutCheck` |

梦境遭遇战检查需要在运行类名后追加一个尚不存在的结果文件路径，例如 `build/rules/dream-result.txt`。这些检查独立运行，Gradle 的普通构建不会自动执行。
