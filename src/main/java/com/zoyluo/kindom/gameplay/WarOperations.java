package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.WarData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class WarOperations {
	private static final int DECLARE_IRON = 30;
	private static final int DECLARE_FOOD = 120;
	private static final int DECLARE_COIN = 180;
	private static final long WAR_COOLDOWN_MILLIS = 30L * 60L * 1000L;

	private WarOperations() {
	}

	public static CityOperations.OperationResult declareWar(ServerPlayerEntity player, KingdomData attacker, KingdomData defender, boolean bypassCost) {
		if (attacker.id.equals(defender.id)) {
			return CityOperations.OperationResult.fail("不能向自己的王国宣战。");
		}
		if (!player.isCreativeLevelTwoOp() && !attacker.canManage(player.getUuid())) {
			return CityOperations.OperationResult.fail("只有本王国管理成员可以宣战。");
		}
		long now = System.currentTimeMillis();
		Optional<WarData> existing = KindomStore.get().wars.stream()
				.filter(war -> war.between(attacker.id, defender.id))
				.filter(war -> now <= war.endsAtMillis + WAR_COOLDOWN_MILLIS)
				.findFirst();
		if (existing.isPresent()) {
			return CityOperations.OperationResult.fail("双方已经处于战争、准备期或战争冷却期。");
		}
		if (!bypassCost && !player.isCreativeLevelTwoOp() && !canPayDeclare(attacker)) {
			return CityOperations.OperationResult.fail("宣战需要：" + declareCostDescription() + "。");
		}
		if (!bypassCost && !player.isCreativeLevelTwoOp()) {
			attacker.add(KingdomResource.IRON, -DECLARE_IRON);
			attacker.add(KingdomResource.FOOD, -DECLARE_FOOD);
			attacker.add(KingdomResource.COIN, -DECLARE_COIN);
		}
		WarData war = new WarData(attacker.id, defender.id, now);
		KindomStore.get().wars.add(war);
		KindomStore.get().save();
		broadcast(player.getServer(), attacker.name + " 已向 " + defender.name + " 宣战。10 分钟后进入战争期。");
		return CityOperations.OperationResult.success("已向 " + defender.name + " 宣战，准备期 10 分钟。");
	}

	public static String declareCostDescription() {
		return "铁 " + DECLARE_IRON + "，粮食 " + DECLARE_FOOD + "，金币 " + DECLARE_COIN;
	}

	public static List<String> warLines(KindomStore store, KingdomData kingdom) {
		List<String> lines = new ArrayList<>();
		long now = System.currentTimeMillis();
		for (WarData war : store.wars) {
			if (!war.involves(kingdom.id)) {
				continue;
			}
			String attacker = store.kingdomById(war.attacker).map(value -> value.name).orElse("未知王国");
			String defender = store.kingdomById(war.defender).map(value -> value.name).orElse("未知王国");
			String state = war.isActive(now) ? "战争期" : now < war.startsAtMillis ? "准备期" : "已结束";
			long targetTime = war.isActive(now) ? war.endsAtMillis : war.startsAtMillis;
			long remainingSeconds = Math.max(0L, (targetTime - now) / 1000L);
			lines.add(attacker + " vs " + defender + "：" + state + "，占领 " + war.attackerCaptures + ":" + war.defenderCaptures + "，剩余 " + remainingSeconds / 60L + " 分钟");
		}
		if (lines.isEmpty()) {
			lines.add("当前没有战争。");
		}
		return lines;
	}

	private static boolean canPayDeclare(KingdomData kingdom) {
		return kingdom.get(KingdomResource.IRON) >= DECLARE_IRON
				&& kingdom.get(KingdomResource.FOOD) >= DECLARE_FOOD
				&& kingdom.get(KingdomResource.COIN) >= DECLARE_COIN;
	}

	private static void broadcast(MinecraftServer server, String message) {
		if (server != null) {
			server.getPlayerManager().broadcast(Text.literal(message), false);
		}
	}
}
