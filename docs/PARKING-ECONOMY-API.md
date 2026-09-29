# 停车经济接入

公共入口为 `top.nanhaiblog.slcatcityfacilities.parking.ParkingCurrencies.register(Currency)`。第三方模组在初始化阶段注册稳定的 `namespace:id`，随后可在停车服务器收费页选择。内置 `slcatcityfacilities:emerald` 不允许覆盖。首版不绑定特定经济模组。

`Currency` 提供 `id()`、`name()`、`symbol()`、`decimals()`、`available(ServerPlayer)`、`debit(ServerPlayer,long)` 和 `credit(ServerPlayer,long)`。名称最多 64 字符，符号最多 16 字符，小数位为 0–9；金额均为最小单位的 `long`，例如小数位为 2 时，125 表示 1.25。累计账单和停车场余额上限为 1,000,000,000,000 最小单位；余额满时先取款。

接入方须遵守以下契约：

- 所有调用同步发生在服务端线程，玩家参数为实际付款或取款人；按 UUID 和当前服务器定位账户。
- `available` 只查询可用性；`debit` 原子扣除全部金额，余额不足返回 `false` 且不能扣款；`credit` 原子发放全部金额。
- 返回 `false` 或抛异常时账户必须完全未修改。禁止已扣款后抛异常、异步完成或重入停车账单操作。远端异步经济服务须提供符合本契约的本地同步适配。
- 成功后停车系统更新账单、余额及日志。重复右键只计算剩余欠费，配置请求复用既有去重和修订校验。
- 停车 SavedData 与外部经济数据库不构成分布式事务；进程在外部到账与世界保存之间崩溃时，需结合接入方账务记录对账。此 API 不承诺跨数据库的崩溃原子性。

用户空手右键出口即整笔支付；绿宝石只扣交互手中的物品，允许分次投入。客户端不能指定金额或收款账户；支付时服务端重验显示目标仍在识别区。

车辆、补票账单及余额全部清空后才能切币。接入方卸载或故障时保留币种及账目，停止扣款和提现；欠费不放行，本来免费的车辆不受影响。

可运行适配示例为 `src/gameTest/java/top/nanhaiblog/slcatcityfacilities/ParkingBillingGameChecks.java` 的 `TestCurrency`：两位小数、余额不足拒绝、服务上下线、扣款和提现，仅存在于测试构建。

```powershell
./tools/gradle.ps1 :1.21.11-neoforge:runGameTestServer -PsignalGameTests '-PsignalTestFilter=slcatcityfacilities:parking' --offline
```
