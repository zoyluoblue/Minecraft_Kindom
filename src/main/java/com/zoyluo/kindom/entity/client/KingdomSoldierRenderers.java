package com.zoyluo.kindom.entity.client;

import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.entity.CitizenEntity;
import com.zoyluo.kindom.entity.EngineerEntity;
import com.zoyluo.kindom.entity.FarmerEntity;
import com.zoyluo.kindom.Kindom;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.util.Identifier;

public final class KingdomSoldierRenderers {
	private static final Identifier MILITIA_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/steve.png");
	private static final Identifier SWORDSMAN_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/alex.png");
	private static final Identifier ARCHER_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/ari.png");
	private static final Identifier CITIZEN_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/efe.png");
	private static final Identifier FARMER_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/kai.png");
	private static final Identifier ENGINEER_TEXTURE = Identifier.of("minecraft", "textures/entity/player/wide/noor.png");

	private KingdomSoldierRenderers() {
	}

	public static void register() {
		EntityRendererRegistry.<AbstractKingdomSoldierEntity>register(Kindom.MILITIA, context -> new KingdomSoldierRenderer<>(context, MILITIA_TEXTURE));
		EntityRendererRegistry.<AbstractKingdomSoldierEntity>register(Kindom.SWORDSMAN, context -> new KingdomSoldierRenderer<>(context, SWORDSMAN_TEXTURE));
		EntityRendererRegistry.<AbstractKingdomSoldierEntity>register(Kindom.ARCHER, context -> new KingdomSoldierRenderer<>(context, ARCHER_TEXTURE));
		EntityRendererRegistry.<CitizenEntity>register(Kindom.CITIZEN, context -> new KingdomSoldierRenderer<>(context, CITIZEN_TEXTURE));
		EntityRendererRegistry.<FarmerEntity>register(Kindom.FARMER, context -> new KingdomSoldierRenderer<>(context, FARMER_TEXTURE));
		EntityRendererRegistry.<EngineerEntity>register(Kindom.ENGINEER, context -> new KingdomSoldierRenderer<>(context, ENGINEER_TEXTURE));
	}
}
