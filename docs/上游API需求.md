# 上游接口跟踪
暂无已确认的框架阻塞。动态读热用 MXT AlchemyHeatSource，药材由 SpiritHerbService 解析，储灵由 ArtifactService 扣除。材料匹配复用 Saturn ItemMatcher。工位权限、批号、撤销通知属于本工程。

新增需求时记录调用场景、现有公开接口的限制、建议签名、数据格式、存档兼容和可重复的验收步骤。

## MXT 1.1.1 接入现状

下表为原始建议。修改版已提供六类入口，公开文件 10678132 缺少这些接口。当前使用 TerminalCultivationEvent、TechniqueActivationEvent、CollectConsumptionEvent、OngoingConsumption、TalismanBrush 和 activateWithMaterials。敛息期间须确认后才允许主修切换和功法授予的主动技能，尚未覆盖全部神识和御器入口。

回刃阵使用 FormationEvents.register 按 cofire:blade 订阅 1 tick 的 Pulse。按阵龄每 5 刻绘制粒子，每 40 刻攻击，第 120 刻最后一击后解阵。MXT 跳过阵心未加载的区块，不补发错过的攻击。入口附件仅保留方位与阵主信息。材料预检保留背包前 36 格及缺料提示，将精确组件副本交给 MXT 执行扣料与费用结算，创造模式仍要求备料且不扣材料。

## MXT 1.1 原始建议

以下是拟议能力，名称仅供讨论。当前项目仍负责异火认可、火谱、队伍判定、工位批次与符纸轨迹。

|优先级|建议扩展点|现状与验收条件|
|---|---|---|
|高|CultivationService 终境修炼策略|无后继时允许按境界提供上限。剩余额度、修为写入和两种重数查询共用策略。用 3000 上限验证溢出与重数刷新，普通境界不变。可移除四处注入。|
|高|FormationWorldAttachment 按类型订阅活动阵|现有节拍为全局 10 tick。按激活时间计算阵龄，支持 5 tick 表现、40 tick 伤害、120 tick 解阵。重载后续算，回调中可安全移除当前阵。|
|高|BrushPigmentService 自定义符笔适配器|当前 isBrush 绑定基座符笔。允许自定义笔注册墨量查询、试扣与提交，验证烟墨成功只扣一次、取消不扣。|
|中|主动功法启动前事件与状态查询|统一调息、神识、御器入口。敛息互斥须在扣费前生效，覆盖不经过 Saturn AbilityUseEvent.Pre 的路径。|
|中|持续消耗查询 activeDrains|按资源列出来源与单位时间耗量。Saturn 可记录开销，MXT 汇总。同步回灵时仍应显示真实支出，停止后移除。|
|中|FormationWorldService 激活与费用提交|结合 Saturn CostPayment 预检材料。取消不扣费，扣款失败不留阵，成功仅提交一次。|

## NeoForge 26.1.2 物品提示 API

调用场景：封火瓶需要根据 `flame` 数据组件显示火谱名称、温度、升温速率和引火路线。

Workshop 已使用 ItemTooltipEvent。封火瓶能否在该事件中取得火谱注册表仍需客户端核验。

验收方法：封火瓶组件写入 `cofire:ember_lotus` 后，客户端悬浮提示应显示烬莲心火的五项火谱信息，服务端取种和移植逻辑不受影响。该需求不阻塞服务端火谱、认主、移种和数据包扩展。

## MXT 内嵌 Catnip 的独立服加载范围（历史）

第 236 批 MXT 1.1.1 隔离专服两阶段均复现四条 DISTXFORM，两次均完成 GameTest。雷云 owner 类型警告未影响定时雷云跨进程跟随，建议 MXT 按实际类型分派读取。见[发布复核](../output/1.0-alpha.1/发布复核.md)。

build/restart2.log 仅看 main 线程，前三条 DISTXFORM 紧跟 catnip-common-client.mixins.json，第四条紧跟 catnip-neoforge.mixins.json。只读检查 mxt-1.0.4.jar 内 META-INF/jarjar/catnip-neoforge-1.0.52+mc26.1.2.jar，前一配置的 mixins 列有 GuiGraphicsExtractorAccessor、MinecraftMixin、ScreenMixin，后一配置列有 LevelRendererMixin。建议依赖维护者将这四项移至各自的 client 数组。以独立服无上述四项类加载错误且客户端仍能打开界面和渲染世界为验收标准。本工程未改写依赖。

## 日用内视的持续耗灵明细

Saturn ResourceHolderAttachment.audit 只有最近一次变化，无法确定仍然生效的持续支出。建议公开只读查询 activeDrains(player, resource)，返回允许本人获知的来源显示名、每秒消耗与有效状态。未知来源保留匿名标记。例为两路每秒 4 和 2 灵，同时每秒回复 1 灵，炼气应只报 4，渡劫列 4 与 2，停止后立即移除，不能根据净变化推算。现阶段显示所耗未明。
## 敛息与主动能力互斥

需要在 MXT 主动调息、神识、御器启动前捕获可取消的意图，以及服务端查询持续神识的接口。建议 BeforeActiveArt(player, ability, intentId) 可取消，确认时复验资格且只结算一次。验收时取消切换应保留敛息且不扣新能力费用，确认后先破息再执行。主修切换和功法主动技能已用 TechniqueActivationEvent 实现三秒内潜行重试确认。其他路径仍需持续状态查询。