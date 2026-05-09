package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.screen.CityCoreScreenHandler;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;

public final class KingdomInteractions {
	private KingdomInteractions() {
	}

	public static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (world.isClient || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity serverPlayer)) {
				return ActionResult.PASS;
			}

			BlockPos pos = hitResult.getBlockPos();
			if (world.getBlockState(pos).isOf(Kindom.CITY_CORE)) {
				return useCityCore(serverPlayer, world, pos);
			}
			if (world.getBlockState(pos).isOf(Blocks.SMITHING_TABLE)) {
				return trainAtBarracks(serverPlayer, world, pos);
			}
			return ActionResult.PASS;
		});
	}

	private static ActionResult useCityCore(ServerPlayerEntity player, World world, BlockPos pos) {
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.coreAt(world, pos);
		if (city.isEmpty()) {
			player.sendMessage(Text.literal("没有找到这座城池的数据。"), false);
			return ActionResult.FAIL;
		}
		Optional<KingdomData> owner = store.kingdomById(city.get().kingdomId);
		if (owner.isEmpty()) {
			player.sendMessage(Text.literal("这座城池没有有效的所属王国。"), false);
			return ActionResult.FAIL;
		}

		ItemStack stack = player.getMainHandStack();
		if (stack.isOf(Kindom.COMMAND_STAFF)) {
			return ActionResult.PASS;
		}
		CityOperations.TrainingPlan plan = CityOperations.TrainingPlan.from(stack.getItem());
		if (plan != null) {
			Optional<KingdomData> playerKingdom = store.kingdomOfPlayer(player.getUuid());
			if (playerKingdom.isEmpty() || !playerKingdom.get().id.equals(owner.get().id)) {
				player.sendMessage(Text.literal("这座主城核心不属于你的王国，不能下达训练命令。"), false);
				return ActionResult.FAIL;
			}
			CityOperations.OperationResult result = CityOperations.queueTraining(player, city.get(), owner.get(), plan, "主城核心");
			player.sendMessage(Text.literal(result.message()), false);
			return result.success() ? ActionResult.SUCCESS : ActionResult.FAIL;
		}

		ResourceConversion conversion = ResourceConversion.from(stack.getItem());
		if (conversion == null) {
			Optional<KingdomData> playerKingdom = store.kingdomOfPlayer(player.getUuid());
			if (playerKingdom.isEmpty() || !playerKingdom.get().id.equals(owner.get().id)) {
				player.sendMessage(Text.literal("这座主城核心不属于你的王国，只能查看简单信息。"), false);
				player.sendMessage(CityOperations.cityReport(city.get(), owner.get()), false);
				return ActionResult.SUCCESS;
			}
			player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
					(syncId, inventory, ignored) -> new CityCoreScreenHandler(syncId, inventory, player, city.get(), owner.get(), pos),
					Text.literal("主城控制台")));
			return ActionResult.SUCCESS;
		}

		Optional<KingdomData> playerKingdom = store.kingdomOfPlayer(player.getUuid());
		if (playerKingdom.isEmpty() || !playerKingdom.get().id.equals(owner.get().id)) {
			player.sendMessage(Text.literal("这座城池不属于你的王国，不能向它提交资源。"), false);
			return ActionResult.FAIL;
		}

		int itemCount = stack.getCount();
		int availableSpace = owner.get().resourceCap() - owner.get().get(conversion.resource());
		if (availableSpace <= 0) {
			player.sendMessage(Text.literal(conversion.resource().displayName() + " 已达到上限 "
					+ owner.get().get(conversion.resource()) + "/" + owner.get().resourceCap() + "。"), false);
			return ActionResult.FAIL;
		}
		int amount = Math.min(itemCount * conversion.amountPerItem(), availableSpace);
		int itemsToConsume = Math.min(itemCount, Math.max(1, (amount + conversion.amountPerItem() - 1) / conversion.amountPerItem()));
		int accepted = owner.get().add(conversion.resource(), amount);
		if (!player.isCreative()) {
			stack.decrement(itemsToConsume);
		}
		store.save();
		player.sendMessage(Text.literal("已提交 " + conversion.resource().displayName() + " x" + accepted + "，当前 "
				+ owner.get().get(conversion.resource()) + "/" + owner.get().resourceCap() + "。"), false);
		return ActionResult.SUCCESS;
	}

	private static ActionResult trainAtBarracks(ServerPlayerEntity player, World world, BlockPos pos) {
		KindomStore store = KindomStore.get();
		Optional<CityData> city = store.cityAt(world, pos);
		if (city.isEmpty()) {
			return ActionResult.PASS;
		}
		Optional<KingdomData> kingdom = store.kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty() || !kingdom.get().hasMember(player.getUuid())) {
			player.sendMessage(Text.literal("这座兵营不属于你的王国。"), false);
			return ActionResult.FAIL;
		}
		if (city.get().barracksX != pos.getX() || city.get().barracksY != pos.getY() || city.get().barracksZ != pos.getZ()) {
			city.get().barracksX = pos.getX();
			city.get().barracksY = pos.getY();
			city.get().barracksZ = pos.getZ();
			store.save();
		}

		CityOperations.TrainingPlan plan = CityOperations.TrainingPlan.from(player.getMainHandStack().getItem());
		if (plan == null) {
			player.sendMessage(Text.literal("主手拿木锄训练农民，木镐训练工兵，木斧训练民兵，木剑训练剑士，弓训练弓兵。"), false);
			return ActionResult.FAIL;
		}
		CityOperations.OperationResult result = CityOperations.queueTraining(player, city.get(), kingdom.get(), plan, "兵营");
		player.sendMessage(Text.literal(result.message()), false);
		return result.success() ? ActionResult.SUCCESS : ActionResult.FAIL;
	}

	private record ResourceConversion(KingdomResource resource, int amountPerItem) {
		private static ResourceConversion from(Item item) {
			if (item == Items.OAK_LOG || item == Items.SPRUCE_LOG || item == Items.BIRCH_LOG || item == Items.JUNGLE_LOG || item == Items.ACACIA_LOG || item == Items.DARK_OAK_LOG || item == Items.MANGROVE_LOG || item == Items.CHERRY_LOG) {
				return new ResourceConversion(KingdomResource.WOOD, 4);
			}
			if (item == Items.COBBLESTONE || item == Items.STONE || item == Items.STONE_BRICKS) {
				return new ResourceConversion(KingdomResource.STONE, 1);
			}
			if (item == Items.IRON_INGOT) {
				return new ResourceConversion(KingdomResource.IRON, 1);
			}
			if (item == Items.WHEAT || item == Items.CARROT || item == Items.POTATO) {
				return new ResourceConversion(KingdomResource.FOOD, 1);
			}
			if (item == Items.GOLD_INGOT) {
				return new ResourceConversion(KingdomResource.COIN, 10);
			}
			if (item == Items.AMETHYST_SHARD) {
				return new ResourceConversion(KingdomResource.CRYSTAL, 1);
			}
			return null;
		}
	}

}
