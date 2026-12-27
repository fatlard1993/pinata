package justfatlard.pinata.integration;

import java.util.List;
import justfatlard.pinata.PartyOffers;
import justfatlard.pinata.PinataParty;
import justfatlard.village_quests.api.DialogueRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Somebody in the village will sell you a party.
 *
 * <p>A pinata has no recipe at all. Until now the only way to get one was an
 * operator typing /pinata spawn, which means that on a server where nobody knows
 * the syntax the block may as well not exist. This is not a nudge toward
 * something you could have crafted; it is the only door in.
 *
 * <p>And nothing is sold. Reputation in this mod buys belonging rather than
 * goods, and a village that likes you enough throwing a party for the children
 * is belonging in its plainest form. Charging for it would turn the one moment
 * here that is purely warm into a transaction.
 *
 * <p>It also only comes up now and then ({@link PartyOffers}), which is the difference between an
 * occasion and a service.
 */
public final class PinataDialogue {
	private PinataDialogue() {}

	private static final String OPTION_ID = "pinata:buy";

	/** High. This is the village deciding you are one of them, not a shop. */
	private static final int MIN_REPUTATION = 45;

	public static void register() {
		// Any profession: this is not specialist knowledge, it is a village that
		// likes an occasion.
		DialogueRegistry.registerUniversalDialogue((villager, player, reputation) -> {
			if (!(villager.level() instanceof ServerLevel world) || !PinataParty.stillTime(world)) return List.of();
			if (!PartyOffers.get(world.getServer()).mayOffer(world, villager.getUUID(), villager.blockPosition())) return List.of();

			return List.of(new DialogueRegistry.DialogueOption(
				OPTION_ID,
				Component.literal("Does anything happen around here for fun?"),
				MIN_REPUTATION, Integer.MAX_VALUE));
		});

		// An idle question should not start a village-wide party by itself. The
		// villager makes the offer; the party begins on the word that means yes.
		DialogueRegistry.registerRichDialogueHandler(OPTION_ID, (villager, player, optionId) -> {
			if (villager.level() instanceof ServerLevel world) PartyOffers.get(world.getServer()).asked(world, villager.blockPosition());
			return DialogueRegistry.Reply.of("We could have a party for the children! I've got a pinata that looks like a sheep. Shall I hang it up?")
				.option("Yes, let's have a party!", PinataDialogue::throwParty)
				.walkAway("Not today, thank you.");
		});
	}

	private static String direction(net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to) {
		int x = to.getX() - from.getX(), z = to.getZ() - from.getZ();
		String ns = z < 0 ? "north" : "south", ew = x < 0 ? "west" : "east";
		// Mostly one way is that way; nearer a diagonal is both.
		if (Math.abs(z) > 2 * Math.abs(x)) return ns;
		return Math.abs(x) > 2 * Math.abs(z) ? ew : ns + "-" + ew;
	}

	private static DialogueRegistry.Reply throwParty(net.minecraft.world.entity.npc.villager.Villager villager,
			ServerPlayer player, String optionId) {
		if (!(player.level() instanceof ServerLevel world)) {
			return DialogueRegistry.Reply.of("Not just now, sorry.").walkAway("All right.");
		}

		net.minecraft.core.BlockPos spot = PinataParty.findPartySpot(world, villager.blockPosition(), player.blockPosition());
		if (spot == null) {
			PartyOffers.get(world.getServer()).nowhereYet(world, villager.blockPosition());
			return DialogueRegistry.Reply.of("There's no room to hang it here! We need some open ground outside. Ask me again when there's space.")
				.walkAway("I'll find some space.");
		}

		boolean showsTheWay = PinataParty.canShowTheWay(villager, spot);
		PinataParty.beginParty(world, spot, villager);
		PartyOffers.get(world.getServer()).partied(world, spot);

		String where = Math.round(Math.sqrt(player.blockPosition().distSqr(spot))) + " steps " + direction(player.blockPosition(), spot) + " of you";
		return DialogueRegistry.Reply.of("I've hung it up outside, " + where + (showsTheWay ? ". Follow me!" : ". I can't get out from here, so go on without me!")
				+ " The children are on their way. Hit it with a stick until it breaks, and treats will fall out!")
			.walkAway(showsTheWay ? "Lead the way!" : "I'll find it.");
	}

}
