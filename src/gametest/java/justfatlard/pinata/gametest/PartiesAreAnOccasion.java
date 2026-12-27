package justfatlard.pinata.gametest;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.pinata.PartyOffers;
import justfatlard.pinata.PinataParty;
import justfatlard.pinata.Treats;
import justfatlard.pinata.block.PinataBlockEntity.ContentEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * A party is offered by few villagers, the same ones all day, and not again in a village that was
 * asked or had one lately, nor once the holidays are over; whoever offers it walks to it; and no
 * two pinatas hold the same.
 */
public final class PartiesAreAnOccasion implements FabricClientGameTest {
	private static final int VILLAGERS = 1000;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, "pinata", session -> {
			Villager[] host = new Villager[1];
			BlockPos[] pinata = new BlockPos[1];
			session.onServer(server -> {
				ServerLevel world = server.overworld();
				offers(world);
				treats();
				BlockPos floor = session.player().blockPosition().atY(150);
				fill(world, floor.offset(-12, -1, -12), floor.offset(12, 6, 12), Blocks.AIR);
				fill(world, floor.offset(-12, -1, -12), floor.offset(12, -1, 12), Blocks.STONE);
				pinata[0] = floor.offset(9, 0, 0);
				host[0] = EntityTypes.VILLAGER.create(world, EntitySpawnReason.COMMAND);
				host[0].snapTo(floor.getX() - 8.5, floor.getY(), floor.getZ() + 0.5);
				host[0].setPersistenceRequired();
				world.addFreshEntity(host[0]);
				session.player().teleportTo(floor.getX() + 0.5, floor.getY(), floor.getZ() - 5.5);
			});
			session.waitTicks(20);
			session.onServer(server -> {
				check(PinataParty.canShowTheWay(host[0], pinata[0]), "a villager on open floor is thought to be shut in");
				PinataParty.beginParty(server.overworld(), pinata[0], host[0]);
			});
			session.waitTicks(300);
			session.onServer(server -> {
				double away = Math.sqrt(host[0].distanceToSqr(pinata[0].getX() + 0.5, pinata[0].getY(), pinata[0].getZ() + 0.5));
				check(away < 5, "the villager who offered the party stands " + away + " blocks from it");
				ServerLevel world = server.overworld();
				fill(world, host[0].blockPosition().offset(-1, 0, -1), host[0].blockPosition().offset(1, 2, 1), Blocks.STONE);
				host[0].snapTo(pinata[0].getX() - 15.5, pinata[0].getY(), pinata[0].getZ() + 0.5);
				BlockPos shut = host[0].blockPosition();
				fill(world, shut.offset(-1, 0, -1), shut.offset(1, 2, 1), Blocks.STONE);
				fill(world, shut, shut.above(), Blocks.AIR);
				check(!PinataParty.canShowTheWay(host[0], pinata[0]), "a villager walled in is thought able to lead the way");
				host[0].discard();
				fill(world, pinata[0].offset(-22, -1, -13), pinata[0].offset(4, 6, 13), Blocks.AIR);
			});
			System.out.println("[pinata test] PASSED PartiesAreAnOccasion");
		});
	}

	private static void offers(ServerLevel world) {
		PartyOffers offers = PartyOffers.get(world.getServer());
		BlockPos asked = new BlockPos(10000, 64, 0), partied = new BlockPos(20000, 64, 0), left = new BlockPos(30000, 64, 0);
		Random random = new Random(3);
		List<UUID> villagers = Stream.generate(() -> new UUID(random.nextLong(), random.nextLong())).limit(VILLAGERS).toList();
		List<UUID> willing = villagers.stream().filter(villager -> offers.mayOffer(world, villager, left, PartyOffers.LAST_DAY)).toList();
		check(willing.size() >= 20 && willing.size() <= 90, willing.size() + " of " + VILLAGERS + " villagers offer a party at once");
		for (int again = 0; again < 50; again++) {
			check(villagers.stream().filter(villager -> offers.mayOffer(world, villager, left, PartyOffers.LAST_DAY)).toList().equals(willing), "asked again the same day, other villagers offer a party");
		}
		offers.asked(world, asked);
		offers.partied(world, partied);
		check(willing.stream().noneMatch(villager -> offers.mayOffer(world, villager, asked.offset(60, 0, 60), PartyOffers.LAST_DAY)), "a village that was just asked offers a party again");
		check(willing.stream().noneMatch(villager -> offers.mayOffer(world, villager, partied.offset(60, 0, 60), PartyOffers.LAST_DAY)), "a village that just had a party offers another");
		offers.nowhereYet(world, asked);
		check(willing.stream().allMatch(villager -> offers.mayOffer(world, villager, asked, PartyOffers.LAST_DAY)), "a village with nowhere to hang one cannot be asked again");
		check(willing.stream().allMatch(villager -> offers.mayOffer(world, villager, left, PartyOffers.LAST_DAY)), "a village far from the party stopped offering one");
		check(willing.stream().noneMatch(villager -> offers.mayOffer(world, villager, left, LocalDate.of(2027, 1, 2))), "a party is offered on 2 January");
		check(willing.stream().anyMatch(villager -> offers.mayOffer(world, villager, left)) == !LocalDate.now().isAfter(PartyOffers.LAST_DAY), "a villager asked today does not go by today's date");
	}

	private static void treats() {
		Set<String> kinds = new HashSet<>(), fillings = new HashSet<>();
		Random random = new Random(3);
		for (int i = 0; i < 100; i++) {
			List<ContentEntry> contents = Treats.roll(random);
			check(contents.size() >= 5, "a pinata holds only " + contents);
			for (ContentEntry entry : contents) {
				check(BuiltInRegistries.ITEM.containsKey(entry.itemId()) && entry.count() > 0, "a pinata holds " + entry);
				kinds.add(entry.itemId().toString());
			}
			fillings.add(contents.stream().map(entry -> entry.itemId() + " " + entry.count()).toList().toString());
		}
		check(fillings.size() > 90, "only " + fillings.size() + " of 100 pinatas held something different");
		check(kinds.size() >= 20, "a hundred pinatas held only " + kinds);
	}

	private static void fill(ServerLevel world, BlockPos from, BlockPos to, Block block) {
		BlockPos.betweenClosed(from, to).forEach(pos -> world.setBlockAndUpdate(pos, block.defaultBlockState()));
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}
