# 生产接入
入口 com.iafenvoy.cofire.crafting.Workshop。在服务端线程读取 Workshop.inspect(stack)，返回批号、锻坯状态、符迹、丹炉阶段及炉上累计成功次数。空批号表示尚无关联。次数随炉流转，不能当作玩家等级。

```java
AutoCloseable subscription = Workshop.subscribe(event -> {
    if (event.successful()) recordOrder(event.batch(), event.artisan(), event.product());
});
```

recordOrder 由接入端实现。Completion 还含 craft、dimension、station、gameTime。product 是物品注册名。design 为具体丹药、符箓或锻造成品的 ID。失败回退至产物物品名。回调同步执行，避免阻塞。停服时调用 subscription.close()。回调异常会记录日志。正常存档重启后仍按批号去重。旧版本已淘汰的记录无法恢复，还真撤销和离线补发尚无保证，外部经济结算应另做对账。

CraftJournal.of(player) 读取服务端手札，find(craft, design) 获取已知条目。successes 为亲制次数，受教初始为零。最近 64 个批号用于同玩家的回调和计数去重，不能保证跨玩家或物品复制后的实物去重。

Workshop.surface(stack) 返回镜坯上已记录的三处高度，空列表表示还没有磨面记录。Workshop.ink(stack) 为可选墨迹状态，含累计墨耗、湿吸次数、干刮次数、湿度罚分和表干游戏刻。

主世界附件 cofire:settled 持久保存已结算批号，对所有维度和玩家的工艺完成通知去重。Workshop.finish 负责通知去重。药炉还在服务端交互开始时调用 Workshop.settled(level, stack)，发现同批已结算则清空旧批次，保留炉具，不再发放丹药或废丹。其他工位须自行在交付前检查。结算账不淘汰旧批号，以保留旧物品或方块实体快照的防重能力。每笔至少增加一个 UUID 的存储空间，长期运行的世界会随结算总量增长。
SplitFlow.read(path) 从 Workshop.inspect(stack).strokes() 提取两支和出口容量，无分隔标记返回 null。test() 检查两支回合、短接、拍数和容量。完整封符仍由服务端按注册谱和费用处理。

DryingRack.Rack.remaining() 返回各在夹批次的剩余加载刻快照，零表示干透待出匣。hasOutput() 表示匣中有物。Workshop 的画符完成事件和手札在玩家领取时结算，station 为架坐标。强取或领取废纸时 successful 为 false。拆架仅掉实物，暂无离线制作者事件补发。
TideSurvey.find(ServerPlayer) 返回 Optional<Finding>，Finding 含服务端命中的方块坐标与连续水深。只返回清水深度大于二的结果，定时提示和外部整合包查询共用此方法。
烬莲心火是异火扩展示例，采用魂土为承火基座、魂灯为邻接火源，三息引火顺序为东-西-西。它提供 920 炉温、8 点升温速率和 30 点火候加成，认主消耗 8 点 cofire:hearth。异火定义仍由 `data/cofire/cofire/flame/*.json` 驱动，第三方数据包可添加同结构火谱。

`TideSurvey` 为 `public final class`，`Finding` 为公开 `record`。`find(ServerPlayer)` 是服务端权威查询入口。
Flame.lookup(RegistryAccess, Identifier) 为公开只读查询入口，返回 Optional<Flame>。整合包可用它读取 cofire:flame 数据包注册表，不需要访问 RainLamp 方块实体字段。
Flame.values(RegistryAccess) 返回所有当前数据包火谱的 Stream，适合生成只读选择器。

### RainLamp.activeId

RainLamp.activeId(Level, BlockPos) 返回燃烧中异火的火谱 Identifier。空盏、熄灭或火谱缺失时返回 Optional.empty()，适合整合包读取当前火源并自行显示或结算。

`FlameGift.strikeCooldown(Player)` 返回异火近战附伤剩余服务端刻数。服务端每五刻将向玩家动作栏发送一次本地化的秒数提示，客户端无需读取私有附着数据。冷却仍由服务端伤害事件判定，换火不会刷新计时。

`FlameGift.active(Player)` 返回玩家当前应召的火谱 ID。空结果表示尚未应召或已收焰，适合整合包在服务端显示能力来源；`FlameGift.known(Player)` 返回不可变的已认可火谱 ID 列表。

### Flame.lookupOrThrow

Flame.lookupOrThrow(RegistryAccess, Identifier) 用于必需火谱，缺失时抛出包含完整 ID 的 IllegalArgumentException。可用于服务端启动检查或整合包兼容性诊断。

缺失火谱的异常路径已纳入独立 GameTest，确保诊断消息包含请求的完整 ID。

Flame.lookup 要求非空 RegistryAccess 和 Identifier；空参数会立即抛出带参数名的 NullPointerException。


`Flame.values` 要求非空 `RegistryAccess`，空值会抛出 `NullPointerException("access")`，避免静默隐藏调用方错误。

## 丹方试炼记录

服务端用 CraftJournal.of(player).trials(formulaId) 查询单方 successes() 与 failures()，各自上限 10000。research() 返回不可变映射。旧手札缺少 research 字段时按空表读取。键为丹方 ID，独立于成品 ID。仅结算通过批次去重且丹方仍可解析时记账。

Workshop.inspect(stack).brewing() 返回 7 表示药性相冲，保留原批号。调和后转到 6（药引）或 3（凝丹），弃炉时以失败结算一次。

Formula.balance(HerbPotency) 返回同气、相冲数值与冲突、增品判定。调用方应传入 SpiritHerbService.EffectChannel.AUXILIARY 的结果并先验证药龄和 placeable()。

Workshop.bevel(stack) 返回两侧磨钝位掩码，0 未磨，1 或 2 单侧，3 双侧。Workshop.pressedEdge(stack) 返回纸边材料 ID，压边时分配工件批号。

BankTrace.current(ServerPlayer) 返回 Optional<Mark>，只读本人当前来岸。foot 为脚下支撑方块，water 为相邻水源，until 使用世界游戏刻，boarded 表示已登舟。

## 分段火候
Workshop.inspect(stack).forge() 与 ForgeBench.Job.inspect().forge() 均可读西、中、东三段 west()、heat()、east()。secondsLeft() 返回实际余秒。Forge.second(zone, wind, capacity, limit) 是一次不可变模型结算，不写世界。Job.wind() 和 zone() 读取砧座当前风门与位置。未启用控火时风门也显示 CLOSED，旧快捷操作仍可用。

## 受力状态
Forge.strain() 返回 Strain(west,center,east,flipped)，每段范围为 -24 到 24。stress() 改为三段绝对值之和，不再表示带方向的弯曲。Forge.flip() 只改变受压面。apply(move,min,max,step,weight) 接受 1 或 2，瞬时计算落锤结果。ForgeBench.Job.pressTicks() 返回服务端剩余刻数，0 表示当前没有待落锤。Forge.relieve(zone,min,max) 对所选范围内首个在温区的非零段消一点。

## 冷却预测
Forge.cool(Forge.Medium) 返回一次变化后的不可变状态。AIR、SAND 分别代表一秒，WATER、OIL 代表瞬时淬火。Move.COOL 现按一秒风冷计算。此模型不修改工位或背包。业务交互由服务端 Quench 校验预览与介质，扣费后写入 cofire:cooling 下次结算时间。

ProofStand.Trial.inspect() 读取架上工件，sides() 的 1 和 2 分别代表西、东端，elapsed() 为两端加载后的有效刻数，上限 60。ProofStand.repairs(stack) 为已退回修整次数。试器架成功交付或报废时发送 Workshop 完成通知，station 是试架坐标。

## 玩家传音

在服务端注册 Whisper.restrict(player -> isInRetreat(player))，返回的 AutoCloseable 用于注销。任一限制返回 true 时不能邀请、接受、发送或接收正文。回调不接触正文，须无副作用。还真切换时在服务端主线程调用 Whisper.resetSessions()，清空同意、邀请、拒听、续话与冷却，禁止重放。单独构造的 Whisper 实例有独立的许可集合，用于隔离场景；正式网络由模组自行托管。无离线队列。
## 营火值守

服务端主线程通过 WatchMeals.ledger(player) 读取不可变 Ledger。ticks 是剩余现场刻，locked 为总占用，pending 为未到餐点的那一笔占用，skipped 为本班免餐数，streak 和 missed 分别是跨班连续免餐与累计缺餐。start、reserve、withdraw、cancel 分别开班、预订、恢复下一餐和提前结清。默认值守使用个人库存，班长三分钟，固定两餐。
### 共用粮仓

外部模组通过 `com.iafenvoy.cofire.registry.CofireRationSources` 在服务端注册供粮来源，取得 AutoCloseable 保存至卸载时关闭。以下代码里的 roster 和 stores 由整合包维护，分别负责班次权限与可供领粮的库存。

```java
var source = Identifier.parse("example:ferry");
var subscription = CofireRationSources.register(source, (player, shift, meal) -> {
    if (!roster.mayEat(player.getUUID(), shift, meal)) return Optional.empty();
    return stores.loadedRations(shift);
});
var duty = new WatchMeals.Assignment(source, shiftId);
boolean started = WatchMeals.startShared(player, duty);
```

在服务端主线程为各成员传入相同的班次 UUID。调用方负责唯一班次、排班和参与资格。已有值守或来源未注册时开班返回 false。Ledger.assignment 保存来源 ID 和班次 UUID，个人旧账本可省略。重启后需要在玩家领餐前重新注册来源。

每次应领餐时才调用 authorisedStore，meal 为 1 或 2。只返回允许此人取餐的 Container，不能在回调里扣粮、重新开班或触发其他结算。模组按槽顺序取第一份合格行粮并调用 setChanged。无授权、仓库不可用或无合格食物时记缺餐，不从背包补拿。已辟谷的餐次不访问公仓。提前交班的补餐只从本人库存取。玩家在线刻推进各自进度，不模拟整合包时间长跳或离线发餐。
SoundingPole.inspect(stack) 返回篙坯的 Rig，非开工坯件返回 null。phase 1、2、3 依次为定脚、调梁及待偏载。ready 使用游戏刻。SoundingPole.depth(level, feet) 返回 0 至 7，0 表示无水，7 表示超过六格。

BalancePlan.KEY 为衡舟器谱注册表。PlumbLine.measure(level, mouth) 返回 Optional<Drop>，mouth 是井沿前一格，空表示无读数，blocks 为 13 表示十二格内未触底。调用方负责井沿视线和玩家触及范围。

## 衡舟 · 分汊漂

服务端主线程调用 RouteBuoy.visibleTo(owner, viewer) 查询当前队伍、距离和持漂状态是否允许观看。此查询无法确认客户端是否实际渲染粒子。BalancePlan.KEY 与 RouteBuoy.KEY 分别用于读取制作和使用规则。

## 异火辨色

Flame.color() 返回 RGB 整数。原构造器仍可用，省略颜色时默认听雨青。

## 衡舟 · 压舷石

服务端线程调用 KeelStone.isMoored(AbstractBoat) 查询当前停舟状态。KeelStone.KEY 和 RouteBuoy.KEY 现在都使用 VoyageRule，原开发期的 RouteBuoy.Rule 已合并。登记归属随船保存，临时停舟仅保留在当前服务端会话中。

## 画符 · 纸源与单次护持

PaperStock.KEY 以已取墨物品 ID 查询纸源。PaperStock.lookup(access, inked) 返回 Optional。Workshop.ink(stack) 取得 InkState 后，用 left(stock.capacity()) 查询实际余墨。moisture() 为按耗墨顺序保留的不可变整数列表，擦改不退墨，旧档缺少的历史不推算。Ward.current(ServerPlayer) 返回仍有效的待触护持，until 是不含截止刻的游戏时间。护持仅在当前角色会话内有效。


## 工位结算防重

Workshop.settled(level, stack) 检查工作物品上的制作批号，Workshop.rejectSettled(context) 可在工位入口拒绝已结算物品。药炉在交付前检查，炼器冷工、镜坯、衡舟试作和画符入口检查已结算副本。试器架上架与侧面取回也检查。晾符架在取符或拆架掉落前清除已结算的成品和夹纸，再推进下一张待领符。世界附件不淘汰已结算批号，因而旧副本持续可识别，存档大小会随工艺结算量增长。

FireSources.remaining(ServerLevel, BlockPos) 返回源点剩余游戏刻数 OptionalLong。已加载且可采返回 0，未加载返回空，不强制加载区块。请在服务端主线程调用。

FireSources.trySpend(level, source) 供服务端主线程在完成引风时调用，成功才可发放火种。区块未加载或尚在冷却时返回 false，重复调用不会延长冷却。旧 spend 方法保留并忽略返回值。

### 行旅工序

服务端使用 level.registryAccess().lookupOrThrow(TravelPattern.KEY).getValue(productId) 读取 com.iafenvoy.cofire.crafting.TravelPattern。键是成品的 Identifier。内置行旅流程在数据缺失时使用 Java 默认值。unlock(finish, number) 接受目标收工游戏刻和从 1 开始的工序号，返回最早可点击的游戏刻，越界抛出 IllegalArgumentException。不要从客户端直接结算工单。

## 敛息互斥

服务端通过 `com.iafenvoy.cofire.cultivation.Concealment.restrict(predicate)` 提供外部持续状态查询。返回 true 会拒绝起功，或在下一次玩家刻、扣费之前打断敛息。查询应无副作用。保留返回的 AutoCloseable，在提供方卸载时关闭。

外部动作发起前调用 `Concealment.focusing(player)` 可检查准备期和持续期。若只有生效后的状态影响玩法，使用 `Concealment.active(player)`。外部提供方负责确认流程和自身扣费。
