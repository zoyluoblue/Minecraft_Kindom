package com.zoyluo.kindom.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.zoyluo.kindom.Kindom;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class KindomStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static KindomStore INSTANCE = new KindomStore();

	public List<KingdomData> kingdoms = new ArrayList<>();
	public List<CityData> cities = new ArrayList<>();
	public List<WarData> wars = new ArrayList<>();
	public List<ArmyGroupData> armyGroups = new ArrayList<>();

	private transient MinecraftServer server;
	private transient Path savePath;

	public static KindomStore get() {
		return INSTANCE;
	}

	public static void load(MinecraftServer server) {
		Path path = server.getSavePath(WorldSavePath.ROOT).resolve("kindom.json");
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				INSTANCE = GSON.fromJson(reader, KindomStore.class);
			} catch (IOException | JsonParseException exception) {
				Kindom.LOGGER.warn("Failed to load kindom data", exception);
				backupCorruptSave(path);
				INSTANCE = new KindomStore();
			}
		} else {
			INSTANCE = new KindomStore();
		}
		if (INSTANCE == null) {
			INSTANCE = new KindomStore();
		}
		INSTANCE.server = server;
		INSTANCE.savePath = path;
		INSTANCE.ensureResourceMaps();
		INSTANCE.recalculateStorageBonuses();
	}

	public void save() {
		if (savePath == null) {
			return;
		}
		recalculateStorageBonuses();
		try {
			Files.createDirectories(savePath.getParent());
			try (Writer writer = Files.newBufferedWriter(savePath)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException exception) {
			Kindom.LOGGER.warn("Failed to save kindom data", exception);
		}
	}

	public Optional<KingdomData> kingdomByName(String name) {
		return kingdoms.stream().filter(kingdom -> kingdom.name != null && kingdom.name.equalsIgnoreCase(name)).findFirst();
	}

	public Optional<KingdomData> kingdomById(UUID id) {
		return kingdoms.stream().filter(kingdom -> kingdom.id.equals(id)).findFirst();
	}

	public Optional<KingdomData> kingdomOfPlayer(UUID playerId) {
		return kingdoms.stream().filter(kingdom -> kingdom.hasMember(playerId)).findFirst();
	}

	public Optional<CityData> cityById(UUID id) {
		return cities.stream().filter(city -> city.id.equals(id)).findFirst();
	}

	public Optional<CityData> cityAt(World world, BlockPos pos) {
		String worldKey = world.getRegistryKey().getValue().toString();
		return cities.stream()
				.filter(city -> worldKey.equals(city.worldKey))
				.filter(city -> {
					long dx = pos.getX() - city.x;
					long dz = pos.getZ() - city.z;
					return dx * dx + dz * dz <= (long) city.radius() * city.radius();
				})
				.findFirst();
	}

	public Optional<CityData> coreAt(World world, BlockPos pos) {
		String worldKey = world.getRegistryKey().getValue().toString();
		return cities.stream()
				.filter(city -> worldKey.equals(city.worldKey))
				.filter(city -> city.x == pos.getX() && city.y == pos.getY() && city.z == pos.getZ())
				.findFirst();
	}

	public boolean areEnemies(UUID firstKingdom, UUID secondKingdom) {
		if (firstKingdom == null || secondKingdom == null || firstKingdom.equals(secondKingdom)) {
			return false;
		}
		long now = System.currentTimeMillis();
		return wars.stream().anyMatch(war -> war.between(firstKingdom, secondKingdom) && war.isActive(now));
	}

	public boolean arePlayersEnemies(ServerPlayerEntity first, ServerPlayerEntity second) {
		Optional<KingdomData> firstKingdom = kingdomOfPlayer(first.getUuid());
		Optional<KingdomData> secondKingdom = kingdomOfPlayer(second.getUuid());
		return firstKingdom.isPresent() && secondKingdom.isPresent() && areEnemies(firstKingdom.get().id, secondKingdom.get().id);
	}

	public boolean canBuild(ServerPlayerEntity player, World world, BlockPos pos) {
		Optional<CityData> city = cityAt(world, pos);
		if (city.isEmpty()) {
			return true;
		}
		Optional<KingdomData> owner = kingdomById(city.get().kingdomId);
		if (owner.map(kingdom -> kingdom.hasMember(player.getUuid())).orElse(false)) {
			return true;
		}
		Optional<KingdomData> playerKingdom = kingdomOfPlayer(player.getUuid());
		return playerKingdom.isPresent() && areEnemies(playerKingdom.get().id, city.get().kingdomId);
	}

	public void disbandKingdom(KingdomData kingdom) {
		cities.removeIf(city -> city.kingdomId.equals(kingdom.id));
		wars.removeIf(war -> war.involves(kingdom.id));
		armyGroups.removeIf(group -> group.kingdomId.equals(kingdom.id));
		kingdoms.removeIf(existing -> existing.id.equals(kingdom.id));
	}

	public void recalculateStorageBonuses() {
		for (KingdomData kingdom : kingdoms) {
			kingdom.storageBonus = 0;
		}
		for (CityData city : cities) {
			Optional<KingdomData> kingdom = kingdomById(city.kingdomId);
			if (kingdom.isEmpty()) {
				continue;
			}
			kingdom.get().storageBonus += Math.max(0, city.warehouseLevel - 1) * 500;
			if (CitySpecialization.from(city.specialization) == CitySpecialization.TRADE) {
				kingdom.get().storageBonus += 500;
			}
		}
	}

	private void ensureResourceMaps() {
		if (kingdoms == null) {
			kingdoms = new ArrayList<>();
		}
		if (cities == null) {
			cities = new ArrayList<>();
		}
		if (wars == null) {
			wars = new ArrayList<>();
		}
		if (armyGroups == null) {
			armyGroups = new ArrayList<>();
		}
		for (KingdomData kingdom : kingdoms) {
			if (kingdom.members == null) {
				kingdom.members = new HashMap<>();
			}
			if (kingdom.cities == null) {
				kingdom.cities = new ArrayList<>();
			}
			if (kingdom.resources == null) {
				kingdom.resources = new EnumMap<>(KingdomResource.class);
			}
			for (KingdomResource resource : KingdomResource.values()) {
				kingdom.resources.putIfAbsent(resource, 0);
			}
			if (kingdom.lastEconomyReport == null) {
				kingdom.lastEconomyReport = new ArrayList<>();
			}
			if (kingdom.completedTasks == null) {
				kingdom.completedTasks = new ArrayList<>();
			}
		}
		for (CityData city : cities) {
			if (city.trainingQueue == null) {
				city.trainingQueue = new ArrayList<>();
			}
			boolean fullInitialCity = city.buildingCount >= 5;
			if (city.warehouseLevel <= 0 && fullInitialCity) {
				city.warehouseLevel = 1;
			}
			if (city.barracksLevel <= 0 && fullInitialCity) {
				city.barracksLevel = 1;
			}
			if (city.farmLevel <= 0 && fullInitialCity) {
				city.farmLevel = 1;
			}
			if (city.arrowTowerLevel <= 0 && fullInitialCity) {
				city.arrowTowerLevel = 1;
			}
			if (city.taskPolicy == null || city.taskPolicy.isBlank()) {
				city.taskPolicy = CityTaskPolicy.BALANCED.id();
			}
			if (city.specialization == null || city.specialization.isBlank()) {
				city.specialization = CitySpecialization.NONE.id();
			}
		}
		for (ArmyGroupData group : armyGroups) {
			if (group.units == null) {
				group.units = new ArrayList<>();
			}
			if (group.state == null || group.state.isBlank()) {
				group.state = "驻守";
			}
			if (group.targetWorldKey == null) {
				group.targetWorldKey = "";
			}
		}
	}

	private static void backupCorruptSave(Path path) {
		try {
			if (Files.exists(path)) {
				Files.move(path, path.resolveSibling(path.getFileName() + ".corrupt." + System.currentTimeMillis()));
			}
		} catch (IOException backupException) {
			Kindom.LOGGER.warn("Failed to back up corrupt kindom data", backupException);
		}
	}
}
