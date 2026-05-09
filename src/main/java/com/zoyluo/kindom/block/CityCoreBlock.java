package com.zoyluo.kindom.block;

import com.mojang.serialization.MapCodec;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class CityCoreBlock extends Block {
	public static final MapCodec<CityCoreBlock> CODEC = createCodec(CityCoreBlock::new);

	public CityCoreBlock(Settings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends Block> getCodec() {
		return CODEC;
	}

	@Override
	public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
		super.onPlaced(world, pos, state, placer, itemStack);
		if (world.isClient || !(placer instanceof ServerPlayerEntity player)) {
			return;
		}
		if (!player.isCreativeLevelTwoOp()) {
			player.sendMessage(Text.literal("手动放置主城核心仅用于管理员调试。生存模式请通过主城控制台建立分城。"), false);
			world.breakBlock(pos, true);
			return;
		}
		KindomStore store = KindomStore.get();
		Optional<KingdomData> kingdom = store.kingdomOfPlayer(player.getUuid());
		if (kingdom.isEmpty()) {
			player.sendMessage(Text.literal("你还没有王国。先使用 /kingdom create <名称> 创建王国。"), false);
			world.breakBlock(pos, true);
			return;
		}
		if (store.cityAt(world, pos).isPresent()) {
			player.sendMessage(Text.literal("这里已经在其他城池范围内，不能建立新城池。"), false);
			world.breakBlock(pos, true);
			return;
		}
		String worldKey = world.getRegistryKey().getValue().toString();
		for (CityData existing : store.cities) {
			if (!worldKey.equals(existing.worldKey)) {
				continue;
			}
			long dx = pos.getX() - existing.x;
			long dz = pos.getZ() - existing.z;
			long minDistance = existing.radius() + 50L;
			if (dx * dx + dz * dz <= minDistance * minDistance) {
				player.sendMessage(Text.literal("这里距离已有城池太近，不能建立新城池。"), false);
				world.breakBlock(pos, true);
				return;
			}
		}
		String cityName = itemStack.get(DataComponentTypes.CUSTOM_NAME) != null ? itemStack.getName().getString() : kingdom.get().name + "城";
		if (store.cities.stream().anyMatch(city -> city.name != null && city.name.equalsIgnoreCase(cityName))) {
			player.sendMessage(Text.literal("城池名称已存在，不能建立新城池。"), false);
			world.breakBlock(pos, true);
			return;
		}
		CityData city = new CityData(cityName, kingdom.get().id, world.getRegistryKey().getValue().toString(), pos.getX(), pos.getY(), pos.getZ());
		city.buildingCount = 1;
		city.warehouseLevel = 0;
		city.barracksLevel = 0;
		city.farmLevel = 0;
		city.arrowTowerLevel = 0;
		store.cities.add(city);
		kingdom.get().cities.add(city.id);
		store.save();
		player.sendMessage(Text.literal("已建立城池：" + city.name + "，半径 " + city.radius() + " 格。"), false);
	}
}
