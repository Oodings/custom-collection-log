package com.customclog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Decides which collection log items the player has chosen to treat as optional. */
final class ClogRules
{
	/** Name fragments that mark an item as a pet when it has not been seen on the All Pets page yet. */
	private static final String[] PET_STARTS = {"pet ", "baby ", "little ", "lil'", "lil "};
	private static final String[] PET_PARTS = {
		" jr.", " cub", "spiderling", "offspring", "orphan", "kalphite princess", "prince black dragon",
		"tiny tempor", "olmlet", "nexling", "youngllef", "smolcano", "tzrek", "rift guardian",
		"chompy chick", "bloodhound", "tangleroot", "giant squirrel"
	};

	/** Every pet on the collection log's All Pets page (OSRS Wiki, Pets/Collection log), lower case. */
	private static final Set<String> PET_NAMES = new java.util.HashSet<>(java.util.Arrays.asList(
		"pet chaos elemental", "pet dagannoth supreme", "pet dagannoth prime", "pet dagannoth rex", "baby mole",
		"kalphite princess", "pet smoke devil", "pet kree'arra", "pet general graardor", "pet zilyana",
		"pet k'ril tsutsaroth", "prince black dragon", "pet kraken", "pet penance queen", "pet dark core",
		"pet snakeling", "chompy chick", "venenatis spiderling", "callisto cub", "vet'ion jr.",
		"scorpia's offspring", "tzrek-jad", "hellpuppy", "abyssal orphan", "heron", "rock golem", "beaver",
		"bloodhound", "giant squirrel", "tangleroot", "rocky", "phoenix", "olmlet", "skotos", "jal-nib-rek",
		"herbi", "noon", "vorki", "lil' zik", "ikkle hydra", "sraracha", "youngllef", "smolcano",
		"little nightmare", "lil' creator", "tiny tempor", "nexling", "abyssal protector", "tumeken's guardian",
		"muphin", "wisp", "butch", "baron", "lil'viathan", "scurry", "smol heredit", "quetzin", "nid",
		"huberte", "moxi", "bran", "yami", "dom", "gull", "soup", "beef", "maggot marquess", "aggy",
		"mr mcgroot"));

	/** Colour variants of these pets are named "<name> (colour)". */
	private static final String[] PET_VARIANTS = {"baby chinchompa", "rift guardian"};

	/** The cosmetic capes earned from raid completion counts (OSRS Wiki). */
	private static final Set<String> RAID_CAPES = new java.util.HashSet<>(java.util.Arrays.asList(
		"xeric's guard", "xeric's warrior", "xeric's sentinel", "xeric's general", "xeric's champion",
		"sinhaza shroud tier 1", "sinhaza shroud tier 2", "sinhaza shroud tier 3", "sinhaza shroud tier 4",
		"sinhaza shroud tier 5", "icthlarin's shroud (tier 1)", "icthlarin's shroud (tier 2)",
		"icthlarin's shroud (tier 3)", "icthlarin's shroud (tier 4)", "icthlarin's shroud (tier 5)",
		"living record (tier 1)", "living record (tier 2)", "living record (tier 3)", "living record (tier 4)",
		"living record (tier 5)"));

	private boolean pets;
	private boolean jars;
	private boolean thirdAge;
	private boolean raidCapes;
	private final List<String> custom = new ArrayList<>();
	private final java.util.Set<String> exceptions = new java.util.HashSet<>();
	private Set<Integer> petIds = java.util.Collections.emptySet();

	void configure(boolean pets, boolean jars, boolean thirdAge, boolean raidCapes, String customNames, String exceptionNames, Set<Integer> petIds)
	{
		this.pets = pets;
		this.jars = jars;
		this.thirdAge = thirdAge;
		this.raidCapes = raidCapes;
		this.petIds = petIds;
		custom.clear();
		exceptions.clear();
		if (exceptionNames != null)
		{
			for (String s : exceptionNames.split(","))
			{
				String t = s.trim().toLowerCase(Locale.ROOT);
				if (!t.isEmpty())
				{
					exceptions.add(t);
				}
			}
		}
		if (customNames != null)
		{
			for (String s : customNames.split(","))
			{
				String t = s.trim().toLowerCase(Locale.ROOT);
				if (!t.isEmpty())
				{
					custom.add(t);
				}
			}
		}
	}

	boolean isIgnored(int itemId, String name)
	{
		String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (exceptions.contains(n))
		{
			return false;
		}
		if (pets && (petIds.contains(itemId) || looksLikePet(n)))
		{
			return true;
		}
		if (jars && n.startsWith("jar of "))
		{
			return true;
		}
		if (raidCapes && RAID_CAPES.contains(n))
		{
			return true;
		}
		if (thirdAge && n.startsWith("3rd age"))
		{
			return true;
		}
		for (String c : custom)
		{
			if (n.contains(c))
			{
				return true;
			}
		}
		return false;
	}

	static boolean looksLikePet(String lowerName)
	{
		if (PET_NAMES.contains(lowerName))
		{
			return true;
		}
		for (String v : PET_VARIANTS)
		{
			if (lowerName.startsWith(v))
			{
				return true;
			}
		}
		for (String s : PET_STARTS)
		{
			if (lowerName.startsWith(s))
			{
				return true;
			}
		}
		for (String s : PET_PARTS)
		{
			if (lowerName.contains(s))
			{
				return true;
			}
		}
		return false;
	}
}
