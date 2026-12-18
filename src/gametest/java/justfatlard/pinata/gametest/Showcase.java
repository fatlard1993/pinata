package justfatlard.pinata.gametest;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme: a pinata hung up on the grass with the village's children round it,
 * and a few sweets already in the grass.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			server.waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			Pictures.stage(context, server, Pictures.AFTERNOON);

			BlockPos lawn = server.computeOnServer(s -> {
				BlockPos spawn = connection.getServerPlayer().blockPosition();
				BlockPos flat = Pictures.flattest(s.overworld(), spawn, "minecraft:plains", 600, 16);
				return flat == null ? spawn : flat;
			});
			Pictures.look(server, Vec3.atBottomCenterOf(lawn).add(0, 4, -8), Vec3.atBottomCenterOf(lawn));
			Pictures.settle(context, connection);

			BlockPos spot = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos ground = Pictures.ground(level, lawn.getX(), lawn.getZ());
				Pictures.clearAround(level, ground, 8, 6);
				return ground;
			});
			server.runCommand("pinata spawn %d %d %d hits=5".formatted(spot.getX(), spot.getY(), spot.getZ()));
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				Vec3 at = Vec3.atBottomCenterOf(spot);
				// Round the far side, so none stands between the camera, off to the west, and the pinata.
				double[][] ring = {{0.3, -2.5}, {2.0, -1.6}, {2.7, 0.4}, {1.8, 2.0}, {0.1, 2.6}};
				for (double[] place : ring) {
					Villager child = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
					child.setAge(-24000);
					Vec3 where = at.add(place[0], 0, place[1]);
					float yaw = (float) Math.toDegrees(Math.atan2(-(at.x - where.x), at.z - where.z));
					child.snapTo(where.x, Pictures.ground(level, (int) Math.floor(where.x), (int) Math.floor(where.z)).getY(), where.z, yaw, 0F);
					child.setYHeadRot(yaw);
					child.setYBodyRot(yaw);
					child.setNoAi(true);
					child.setPersistenceRequired();
					level.addFreshEntity(child);
				}
				ItemStack[] sweets = {new ItemStack(Items.COOKIE), new ItemStack(Items.SWEET_BERRIES),
					new ItemStack(Items.GLOW_BERRIES), new ItemStack(Items.COOKIE), new ItemStack(Items.EMERALD)};
				double[][] strewn = {{-1.3, -0.9}, {-1.6, 0.7}, {-0.6, 1.4}, {-2.1, -0.2}, {-0.9, -1.6}};
				for (int i = 0; i < sweets.length; i++) {
					ItemEntity item = new ItemEntity(level, at.x + strewn[i][0], at.y + 0.05, at.z + strewn[i][1], sweets[i], 0, 0, 0);
					item.setNeverPickUp();
					item.setUnlimitedLifetime();
					level.addFreshEntity(item);
				}
			});
			context.waitTicks(20);
			Vec3 subject = Vec3.atBottomCenterOf(spot).add(0, 1.0, 0);
			Vec3 camera = server.computeOnServer(s -> Pictures.vantage(s.overworld(), subject, 6, 0.3, 90));
			if (camera == null) throw new AssertionError("nowhere near the pinata can see it");
			Pictures.look(server, camera, subject);
			Pictures.shoot(context, connection, "party");
		}
	}
}
