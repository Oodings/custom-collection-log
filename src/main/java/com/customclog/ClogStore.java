package com.customclog;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** What the plugin has learned about each collection log entry, from the pages the player has opened. */
final class ClogStore
{
	private static final String ENTRY_SEP = ";;";

	/** Entry name to (item id to whether the player owns it). */
	private final Map<String, Map<Integer, Boolean>> entries = new LinkedHashMap<>();
	private final Set<Integer> petIds = new HashSet<>();

	Set<Integer> petIds()
	{
		return petIds;
	}

	boolean knows(String entry)
	{
		return entries.containsKey(entry);
	}

	/** Records an entry page, returning true if anything changed. */
	boolean record(String entry, Map<Integer, Boolean> items)
	{
		Map<Integer, Boolean> old = entries.put(entry, new LinkedHashMap<>(items));
		boolean changed = old == null || !old.equals(items);
		if ("All Pets".equals(entry) && petIds.addAll(items.keySet()))
		{
			changed = true;
		}
		return changed;
	}

	Map<Integer, Boolean> items(String entry)
	{
		return entries.get(entry);
	}

	void clear()
	{
		entries.clear();
		petIds.clear();
	}

	String serialize()
	{
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, Map<Integer, Boolean>> e : entries.entrySet())
		{
			if (sb.length() > 0)
			{
				sb.append(ENTRY_SEP);
			}
			sb.append(e.getKey()).append('=');
			boolean first = true;
			for (Map.Entry<Integer, Boolean> i : e.getValue().entrySet())
			{
				if (!first)
				{
					sb.append(',');
				}
				first = false;
				sb.append(i.getKey()).append(':').append(i.getValue() ? '1' : '0');
			}
		}
		return sb.toString();
	}

	void load(String data)
	{
		entries.clear();
		if (data == null || data.isEmpty())
		{
			return;
		}
		for (String part : data.split(ENTRY_SEP))
		{
			int eq = part.lastIndexOf('=');
			if (eq <= 0)
			{
				continue;
			}
			Map<Integer, Boolean> items = new LinkedHashMap<>();
			String list = part.substring(eq + 1);
			if (!list.isEmpty())
			{
				for (String s : list.split(","))
				{
					int c = s.indexOf(':');
					if (c <= 0)
					{
						continue;
					}
					try
					{
						items.put(Integer.parseInt(s.substring(0, c)), s.endsWith(":1"));
					}
					catch (NumberFormatException ignored)
					{
					}
				}
			}
			String name = part.substring(0, eq);
			entries.put(name, items);
			if ("All Pets".equals(name))
			{
				petIds.addAll(items.keySet());
			}
		}
	}
}
