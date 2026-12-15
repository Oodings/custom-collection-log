package com.customclog;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.StructComposition;

/** Every collection log entry and its items, read from the game's own data. */
final class ClogCache
{
	/** Enum of the top level tabs (Bosses, Raids, ...). */
	private static final int TABS_ENUM = 2102;
	/** Tab struct param: enum of the entry structs on that tab. */
	private static final int TAB_ENTRIES_PARAM = 683;
	/** Entry struct param: the entry's name. */
	private static final int ENTRY_NAME_PARAM = 689;
	/** Entry struct param: enum of the entry's items. */
	private static final int ENTRY_ITEMS_PARAM = 690;
	/** Item ids the log swaps for others (to stop a dupe); key is replaced by value. */
	private static final int REPLACEMENTS_ENUM = 3721;
	static final String ALL_PETS = "All Pets";

	private final Map<String, int[]> entries = new LinkedHashMap<>();
	private final Set<Integer> allItems = new HashSet<>();

	boolean isLoaded()
	{
		return !entries.isEmpty();
	}

	/** Must run on the client thread. */
	void load(Client client)
	{
		entries.clear();
		allItems.clear();
		Map<Integer, Integer> replace = new LinkedHashMap<>();
		EnumComposition replacements = client.getEnum(REPLACEMENTS_ENUM);
		if (replacements != null)
		{
			int[] keys = replacements.getKeys();
			int[] vals = replacements.getIntVals();
			for (int i = 0; i < keys.length && i < vals.length; i++)
			{
				replace.put(keys[i], vals[i]);
			}
		}

		for (int tabStructId : client.getEnum(TABS_ENUM).getIntVals())
		{
			StructComposition tab = client.getStructComposition(tabStructId);
			for (int entryStructId : client.getEnum(tab.getIntValue(TAB_ENTRIES_PARAM)).getIntVals())
			{
				StructComposition entry = client.getStructComposition(entryStructId);
				String name = entry.getStringValue(ENTRY_NAME_PARAM);
				int[] items = client.getEnum(entry.getIntValue(ENTRY_ITEMS_PARAM)).getIntVals().clone();
				for (int i = 0; i < items.length; i++)
				{
					items[i] = replace.getOrDefault(items[i], items[i]);
					allItems.add(items[i]);
				}
				if (name != null)
				{
					entries.put(name, items);
				}
			}
		}
	}

	int[] items(String entry)
	{
		return entries.get(entry);
	}

	Set<Integer> allItems()
	{
		return Collections.unmodifiableSet(allItems);
	}

	Set<Integer> petIds()
	{
		Set<Integer> pets = new HashSet<>();
		int[] items = entries.get(ALL_PETS);
		if (items != null)
		{
			for (int id : items)
			{
				pets.add(id);
			}
		}
		return pets;
	}
}
