package justfatlard.pinata;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which villagers feel like a party today, and which villages have had one, or been told not today,
 * too lately to bring it up again. An occasion that comes round every conversation is not one.
 *
 * <p>Counted in time played rather than by the sun, which every night slept through hurries along.
 */
public final class PartyOffers extends SavedData {
	/** The parties are for these holidays: nobody offers one once this day is over where the server runs. */
	public static final LocalDate LAST_DAY = LocalDate.of(2027, 1, 1);

	private static final long DAY = 24000;
	private static final long AFTER_A_PARTY = 20 * DAY, AFTER_ASKING = 7 * DAY;
	/** Villagers in a hundred who would throw one on any one day. */
	private static final int IN_THE_MOOD = 5;
	/** As far as a village reaches from anybody in it. */
	private static final int VILLAGE = 128;

	private record Quiet(ResourceKey<Level> dimension, BlockPos at, long until) {
		static final Codec<Quiet> CODEC = RecordCodecBuilder.create(fields -> fields.group(
			ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Quiet::dimension),
			BlockPos.CODEC.fieldOf("at").forGetter(Quiet::at),
			Codec.LONG.fieldOf("until").forGetter(Quiet::until)).apply(fields, Quiet::new));
	}

	private static final Codec<PartyOffers> CODEC = Quiet.CODEC.listOf().fieldOf("quiet").codec()
		.xmap(PartyOffers::new, offers -> List.copyOf(offers.quiet));
	private static final SavedDataType<PartyOffers> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath(Pinata.MOD_ID, "party_offers"), PartyOffers::new, CODEC, DataFixTypes.LEVEL);

	private final List<Quiet> quiet;

	private PartyOffers() {
		this(List.of());
	}

	private PartyOffers(List<Quiet> quiet) {
		this.quiet = new ArrayList<>(quiet);
	}

	public static PartyOffers get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	/** Whether this villager would offer a party now: the same answer all day, however often it is asked. */
	public boolean mayOffer(ServerLevel level, UUID villager, BlockPos at) {
		return mayOffer(level, villager, at, LocalDate.now());
	}

	public boolean mayOffer(ServerLevel level, UUID villager, BlockPos at, LocalDate today) {
		if (today.isAfter(LAST_DAY)) return false;
		long now = level.getGameTime();
		if (quiet.removeIf(village -> village.until() <= now)) setDirty();
		if (!inTheMood(villager, now / DAY)) return false;
		return quiet.stream().noneMatch(village -> near(village, level, at));
	}

	private static boolean near(Quiet village, ServerLevel level, BlockPos at) {
		return village.dimension().equals(level.dimension()) && village.at().closerThan(at, VILLAGE);
	}

	/** The villager has brought it up: the village leaves it a while, whatever the answer. */
	public void asked(ServerLevel level, BlockPos at) {
		keepQuiet(level, at, AFTER_ASKING);
	}

	/** There was nowhere to hang it: the village may be asked again once there is. */
	public void nowhereYet(ServerLevel level, BlockPos at) {
		if (quiet.removeIf(village -> near(village, level, at))) setDirty();
	}

	public void partied(ServerLevel level, BlockPos at) {
		keepQuiet(level, at, AFTER_A_PARTY);
	}

	private void keepQuiet(ServerLevel level, BlockPos at, long time) {
		quiet.add(new Quiet(level.dimension(), at.immutable(), level.getGameTime() + time));
		setDirty();
	}

	private static boolean inTheMood(UUID villager, long day) {
		long mixed = (villager.getLeastSignificantBits() ^ day * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
		return Math.floorMod(mixed ^ mixed >>> 31, 100) < IN_THE_MOOD;
	}
}
