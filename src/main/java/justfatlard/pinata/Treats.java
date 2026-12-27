package justfatlard.pinata;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import justfatlard.pinata.block.PinataBlockEntity.ContentEntry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/** What a pinata holds when nobody has said: sweets, a pudding, a toy or two and fireworks, different every time. */
public final class Treats {
	private Treats() {}

	/** One of these may come out, {@code least} to {@code most} of it. */
	private record Treat(Identifier item, int least, int most) {
		static Treat of(String id, int least, int most) {
			return new Treat(Identifier.parse(id), least, most);
		}

		boolean known() {
			return BuiltInRegistries.ITEM.containsKey(item);
		}
	}

	/** Those of a mod that is not here are passed over. */
	private static final List<Treat> SWEETS = List.of(Treat.of("cookie", 3, 6), Treat.of("sweet_berries", 2, 5), Treat.of("glow_berries", 2, 4),
		Treat.of("honey_bottle", 1, 2), Treat.of("apple", 1, 3), Treat.of("melon_slice", 2, 5), Treat.of("sugar", 2, 4),
		Treat.of("lets-cook-justfatlard:rock_candy", 1, 3), Treat.of("lets-cook-justfatlard:caramel_apple", 1, 2), Treat.of("lets-cook-justfatlard:pretzel", 1, 3));
	private static final List<Treat> PUDDINGS = List.of(Treat.of("cake", 1, 1), Treat.of("pumpkin_pie", 1, 2),
		Treat.of("lets-cook-justfatlard:ice_cream", 1, 2), Treat.of("lets-cook-justfatlard:berry_ice_cream", 1, 2),
		Treat.of("lets-cook-justfatlard:melon_ice_cream", 1, 2), Treat.of("lets-cook-justfatlard:glow_ice_cream", 1, 2),
		Treat.of("lets-cook-justfatlard:cookie_ice_cream", 1, 2), Treat.of("lets-cook-justfatlard:chocolate_cake", 1, 1),
		Treat.of("lets-cook-justfatlard:whole_sweet_berry_pie", 1, 1));
	private static final List<Treat> TOYS = List.of(Treat.of("snowball", 3, 8), Treat.of("slime_ball", 1, 3), Treat.of("egg", 1, 4), Treat.of("note_block", 1, 1),
		Treat.of("painting", 1, 1), Treat.of("carved_pumpkin", 1, 1), Treat.of("wind_charge", 1, 3), Treat.of("name_tag", 1, 1), Treat.of("experience_bottle", 1, 4),
		Treat.of("amethyst_shard", 1, 4), Treat.of("emerald", 1, 2));

	private static final int[] COLOURS = {0xDE2B2B, 0xFF8A1E, 0xFFE135, 0x43C443, 0x3F8CFF, 0xA34DE0, 0xFF7AC8, 0xFFFFFF};

	public static List<ContentEntry> roll(Random random) {
		List<ContentEntry> contents = new ArrayList<>();
		pick(contents, SWEETS, 2 + random.nextInt(2), random);
		pick(contents, PUDDINGS, 1 + random.nextInt(2), random);
		pick(contents, TOYS, 1 + random.nextInt(2), random);
		for (int rockets = 1 + random.nextInt(3); rockets > 0; rockets--) contents.add(ContentEntry.of(firework(random), 1));
		return contents;
	}

	private static void pick(List<ContentEntry> contents, List<Treat> from, int kinds, Random random) {
		List<Treat> known = new ArrayList<>(from.stream().filter(Treat::known).toList());
		Collections.shuffle(known, random);
		for (Treat treat : known.subList(0, Math.min(kinds, known.size()))) {
			contents.add(new ContentEntry(treat.item(), treat.least() + random.nextInt(treat.most() - treat.least() + 1)));
		}
	}

	private static ItemStack firework(Random random) {
		FireworkExplosion.Shape[] shapes = {FireworkExplosion.Shape.SMALL_BALL, FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.BURST};
		IntList burst = IntList.of(COLOURS[random.nextInt(COLOURS.length)], COLOURS[random.nextInt(COLOURS.length)]);
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + random.nextInt(2),
			List.of(new FireworkExplosion(shapes[random.nextInt(shapes.length)], burst, IntList.of(), random.nextBoolean(), random.nextBoolean()))));
		return rocket;
	}
}
