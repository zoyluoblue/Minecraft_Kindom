package com.zoyluo.kindom.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.World;

public class MilitiaEntity extends AbstractKingdomSoldierEntity {
	public MilitiaEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
		equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_AXE));
	}

	public static DefaultAttributeContainer.Builder createMilitiaAttributes() {
		return createSoldierAttributes(18.0D, 3.0D, 1.0D, 0.25D, 32.0D);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return createMilitiaAttributes();
	}
}
