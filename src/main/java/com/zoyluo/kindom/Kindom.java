package com.zoyluo.kindom;

import com.zoyluo.kindom.block.CityCoreBlock;
import com.zoyluo.kindom.command.KingdomCommand;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.data.WarData;
import com.zoyluo.kindom.entity.ArcherEntity;
import com.zoyluo.kindom.entity.CitizenEntity;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.entity.EngineerEntity;
import com.zoyluo.kindom.entity.FarmerEntity;
import com.zoyluo.kindom.entity.MilitiaEntity;
import com.zoyluo.kindom.entity.SwordsmanEntity;
import com.zoyluo.kindom.gameplay.KingdomEconomy;
import com.zoyluo.kindom.gameplay.KingdomDefense;
import com.zoyluo.kindom.gameplay.KingdomInteractions;
import com.zoyluo.kindom.gameplay.KingdomNpcThreats;
import com.zoyluo.kindom.gameplay.KingdomTraining;
import com.zoyluo.kindom.item.CommandStaffItem;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class Kindom implements ModInitializer {
	public static final String MOD_ID = "kindom";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final Identifier CITY_CORE_ID = id("city_core");
	private static final long CORE_ATTACK_COOLDOWN_MILLIS = 1_500L;
	private static final Map<java.util.UUID, Long> CORE_ATTACK_TIMES = new HashMap<>();
	private static final Identifier COMMAND_STAFF_ID = id("command_staff");
	private static final Identifier GROUP_ID = id("kindom");
	private static final Identifier MILITIA_ID = id("militia");
	private static final Identifier SWORDSMAN_ID = id("swordsman");
	private static final Identifier ARCHER_ID = id("archer");
	private static final Identifier CITIZEN_ID = id("citizen");
	private static final Identifier FARMER_ID = id("farmer");
	private static final Identifier ENGINEER_ID = id("engineer");

	public static final Block CITY_CORE = registerBlock(CITY_CORE_ID, new CityCoreBlock(AbstractBlock.Settings.copy(Blocks.LODESTONE)
			.registryKey(RegistryKey.of(RegistryKeys.BLOCK, CITY_CORE_ID))
			.mapColor(MapColor.GOLD)
			.sounds(BlockSoundGroup.METAL)
			.strength(12.0F, 1200.0F)));

	public static final Item COMMAND_STAFF = Registry.register(
			Registries.ITEM,
			COMMAND_STAFF_ID,
			new CommandStaffItem(new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, COMMAND_STAFF_ID)).maxCount(1))
	);

	public static final EntityType<MilitiaEntity> MILITIA = Registry.register(
			Registries.ENTITY_TYPE,
			MILITIA_ID,
			EntityType.Builder.create(MilitiaEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, MILITIA_ID))
	);

	public static final EntityType<SwordsmanEntity> SWORDSMAN = Registry.register(
			Registries.ENTITY_TYPE,
			SWORDSMAN_ID,
			EntityType.Builder.create(SwordsmanEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, SWORDSMAN_ID))
	);

	public static final EntityType<ArcherEntity> ARCHER = Registry.register(
			Registries.ENTITY_TYPE,
			ARCHER_ID,
			EntityType.Builder.create(ArcherEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, ARCHER_ID))
	);

	public static final EntityType<CitizenEntity> CITIZEN = Registry.register(
			Registries.ENTITY_TYPE,
			CITIZEN_ID,
			EntityType.Builder.create(CitizenEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, CITIZEN_ID))
	);

	public static final EntityType<FarmerEntity> FARMER = Registry.register(
			Registries.ENTITY_TYPE,
			FARMER_ID,
			EntityType.Builder.create(FarmerEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, FARMER_ID))
	);

	public static final EntityType<EngineerEntity> ENGINEER = Registry.register(
			Registries.ENTITY_TYPE,
			ENGINEER_ID,
			EntityType.Builder.create(EngineerEntity::new, SpawnGroup.CREATURE)
					.dimensions(0.6F, 1.95F)
					.maxTrackingRange(64)
					.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, ENGINEER_ID))
	);

	public static final ItemGroup KINDOM_GROUP = Registry.register(
			Registries.ITEM_GROUP,
			RegistryKey.of(RegistryKeys.ITEM_GROUP, GROUP_ID),
			FabricItemGroup.builder()
					.icon(() -> new ItemStack(CITY_CORE))
					.displayName(Text.translatable("itemGroup.kindom.kindom"))
					.entries((context, entries) -> {
						entries.add(CITY_CORE);
						entries.add(COMMAND_STAFF);
					})
					.build()
	);

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(KindomStore::load);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> KindomStore.get().save());
		FabricDefaultAttributeRegistry.register(MILITIA, MilitiaEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SWORDSMAN, SwordsmanEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ARCHER, ArcherEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CITIZEN, CitizenEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(FARMER, FarmerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(ENGINEER, EngineerEntity.createAttributes());
		KingdomCommand.register();
		KingdomDefense.register();
		KingdomEconomy.register();
		KingdomInteractions.register();
		KingdomNpcThreats.register();
		KingdomTraining.register();
		registerProtection();
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	private static Block registerBlock(Identifier id, Block block) {
		Registry.register(Registries.BLOCK, id, block);
		Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, id))));
		return block;
	}

	private static void registerProtection() {
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
			if (!(player instanceof ServerPlayerEntity serverPlayer)) {
				return true;
			}
			if (serverPlayer.isCreativeLevelTwoOp()) {
				return true;
			}
			if (!KindomStore.get().canBuild(serverPlayer, world, pos)) {
				serverPlayer.sendMessage(Text.literal("这里属于其他王国城池，和平期间不能破坏。"), true);
				return false;
			}
			return true;
		});
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (world.isClient || !(player instanceof ServerPlayerEntity serverPlayer)) {
				return ActionResult.PASS;
			}
			return KindomStore.get().coreAt(world, pos).map(city -> {
				var attacker = KindomStore.get().kingdomOfPlayer(serverPlayer.getUuid());
				if (attacker.isEmpty() || attacker.get().id.equals(city.kingdomId)) {
					return ActionResult.PASS;
				}
				if (!KindomStore.get().areEnemies(attacker.get().id, city.kingdomId)) {
					serverPlayer.sendMessage(Text.literal("只有战争期才能攻击敌方主城核心。"), true);
					return ActionResult.FAIL;
				}
				int alliedSoldiers = world.getEntitiesByClass(AbstractKingdomSoldierEntity.class, new Box(pos).expand(10.0D),
						soldier -> attacker.get().id.equals(soldier.getKingdomId())).size();
				if (alliedSoldiers <= 0) {
					serverPlayer.sendMessage(Text.literal("需要至少 1 名本国士兵抵达核心附近，才能推进攻城。"), true);
					return ActionResult.FAIL;
				}
				long now = System.currentTimeMillis();
				long lastHit = CORE_ATTACK_TIMES.getOrDefault(city.id, 0L);
				if (now - lastHit < CORE_ATTACK_COOLDOWN_MILLIS) {
					serverPlayer.sendMessage(Text.literal("攻城队伍正在重新集结。"), true);
					return ActionResult.SUCCESS;
				}
				CORE_ATTACK_TIMES.put(city.id, now);
				int damage = Math.min(50, 8 + alliedSoldiers * 6);
				city.coreHealth = Math.max(0, city.coreHealth - damage);
				city.captureProgress = Math.min(100, 100 - city.coreHealth * 100 / city.maxHealth());
				if (city.coreHealth == 0) {
					KindomStore store = KindomStore.get();
					var oldOwnerId = city.kingdomId;
					var oldOwnerName = store.kingdomById(oldOwnerId).map(kingdom -> kingdom.name).orElse("未知王国");
					store.wars.stream()
							.filter(war -> war.between(attacker.get().id, oldOwnerId) && war.isActive(System.currentTimeMillis()))
							.findFirst()
							.ifPresent(war -> recordCapture(war, attacker.get().id));
					store.kingdomById(oldOwnerId).ifPresent(oldOwner -> {
						oldOwner.cities.remove(city.id);
						if (city.id.equals(oldOwner.capitalCityId)) {
							oldOwner.capitalCityId = oldOwner.cities.isEmpty() ? null : oldOwner.cities.getFirst();
						}
					});
					city.kingdomId = attacker.get().id;
					city.coreHealth = city.maxHealth();
					city.captureProgress = 0;
					if (!attacker.get().cities.contains(city.id)) {
						attacker.get().cities.add(city.id);
					}
					if (attacker.get().capitalCityId == null) {
						attacker.get().capitalCityId = city.id;
					}
					store.recalculateStorageBonuses();
					rewardCapture(attacker.get(), city.level);
					world.getServer().getPlayerManager().broadcast(Text.literal(attacker.get().name + " 从 " + oldOwnerName + " 手中占领了城池 " + city.name + "，获得占领奖励。"), false);
				} else {
					serverPlayer.sendMessage(Text.literal("主城核心生命：" + city.coreHealth + "/" + city.maxHealth() + "，占领进度：" + city.captureProgress + "%"), true);
				}
				KindomStore.get().save();
				return ActionResult.SUCCESS;
			}).orElse(ActionResult.PASS);
		});
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (world.isClient || !(player instanceof ServerPlayerEntity serverPlayer)) {
				return ActionResult.PASS;
			}
			if (world.getBlockState(hitResult.getBlockPos()).isOf(CITY_CORE) || world.getBlockState(hitResult.getBlockPos()).isOf(Blocks.SMITHING_TABLE)) {
				return ActionResult.PASS;
			}
			if (serverPlayer.isCreativeLevelTwoOp()) {
				return ActionResult.PASS;
			}
			if (!KindomStore.get().canBuild(serverPlayer, world, hitResult.getBlockPos())) {
				serverPlayer.sendMessage(Text.literal("这里属于其他王国城池，和平期间不能操作。"), true);
				return ActionResult.FAIL;
			}
			return ActionResult.PASS;
		});
	}

	private static void recordCapture(WarData war, java.util.UUID attackerKingdomId) {
		if (war.attacker.equals(attackerKingdomId)) {
			war.attackerCaptures++;
		} else if (war.defender.equals(attackerKingdomId)) {
			war.defenderCaptures++;
		}
	}

	private static void rewardCapture(KingdomData kingdom, int cityLevel) {
		int scale = Math.max(1, cityLevel);
		kingdom.add(KingdomResource.WOOD, 120 * scale);
		kingdom.add(KingdomResource.STONE, 120 * scale);
		kingdom.add(KingdomResource.IRON, 20 * scale);
		kingdom.add(KingdomResource.FOOD, 120 * scale);
		kingdom.add(KingdomResource.COIN, 80 * scale);
		if (cityLevel >= 3) {
			kingdom.add(KingdomResource.CRYSTAL, 4 * (cityLevel - 2));
		}
	}
}
