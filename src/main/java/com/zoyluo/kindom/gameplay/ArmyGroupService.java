package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.ArmyGroupData;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;
import java.util.UUID;

public final class ArmyGroupService {
	private ArmyGroupService() {
	}

	public static ArmyGroupData defaultGroup(KingdomData kingdom, UUID cityId) {
		KindomStore store = KindomStore.get();
		Optional<ArmyGroupData> existing = store.armyGroups.stream()
				.filter(group -> group.kingdomId.equals(kingdom.id))
				.filter(group -> cityId == null || group.cityId == null || cityId.equals(group.cityId))
				.findFirst();
		if (existing.isPresent()) {
			ArmyGroupData group = existing.get();
			if (group.cityId == null && cityId != null) {
				group.cityId = cityId;
			}
			return group;
		}
		ArmyGroupData group = new ArmyGroupData("第一编队", kingdom.id, cityId);
		store.armyGroups.add(group);
		return group;
	}

	public static Text addUnit(ServerPlayerEntity player, AbstractKingdomSoldierEntity soldier) {
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty() || !kingdom.get().id.equals(soldier.getKingdomId())) {
			return Text.literal("只能编组自己王国的士兵。");
		}
		ArmyGroupData group = defaultGroup(kingdom.get(), soldier.getCityId());
		if (!group.units.contains(soldier.getUuid())) {
			group.units.add(soldier.getUuid());
		}
		KindomStore.get().save();
		return Text.literal("已将士兵加入 " + group.name + "，当前人数 " + group.units.size() + "。");
	}

	public static Text removeUnit(ServerPlayerEntity player, AbstractKingdomSoldierEntity soldier) {
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty() || !kingdom.get().id.equals(soldier.getKingdomId())) {
			return Text.literal("只能调整自己王国的士兵。");
		}
		ArmyGroupData group = defaultGroup(kingdom.get(), soldier.getCityId());
		group.units.remove(soldier.getUuid());
		KindomStore.get().save();
		return Text.literal("已将士兵移出 " + group.name + "，当前人数 " + group.units.size() + "。");
	}

	public static Text setGatherPoint(ServerPlayerEntity player, World world, BlockPos pos) {
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			return Text.literal("你还没有加入王国。");
		}
		ArmyGroupData group = defaultGroup(kingdom.get(), null);
		setTarget(group, "集结", world, pos, null);
		KindomStore.get().save();
		return Text.literal(group.name + " 已设置集结点：" + pos.getX() + " " + pos.getY() + " " + pos.getZ());
	}

	public static Text setCityTarget(ServerPlayerEntity player, World world, CityData city) {
		Optional<KingdomData> kingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			return Text.literal("你还没有加入王国。");
		}
		String state = kingdom.get().id.equals(city.kingdomId) ? "回防" : "进攻";
		if (!kingdom.get().id.equals(city.kingdomId) && !KindomStore.get().areEnemies(kingdom.get().id, city.kingdomId)) {
			return Text.literal("只能把战争期敌方城池设为进攻目标。");
		}
		ArmyGroupData group = defaultGroup(kingdom.get(), null);
		setTarget(group, state, world, new BlockPos(city.x, city.y, city.z), city.id);
		KindomStore.get().save();
		return Text.literal(group.name + " 已设置为" + state + "：" + city.name);
	}

	public static Optional<ArmyGroupData> groupForUnit(UUID unitId) {
		return KindomStore.get().armyGroups.stream()
				.filter(group -> group.units.contains(unitId))
				.findFirst();
	}

	public static void removeUnit(UUID unitId) {
		boolean changed = false;
		for (ArmyGroupData group : KindomStore.get().armyGroups) {
			changed |= group.units.remove(unitId);
		}
		if (changed) {
			KindomStore.get().save();
		}
	}

	private static void setTarget(ArmyGroupData group, String state, World world, BlockPos pos, UUID cityId) {
		group.state = state;
		group.targetWorldKey = world.getRegistryKey().getValue().toString();
		group.targetX = pos.getX();
		group.targetY = pos.getY();
		group.targetZ = pos.getZ();
		group.targetCityId = cityId;
	}
}
