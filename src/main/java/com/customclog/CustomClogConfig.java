package com.customclog;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(CustomClogConfig.GROUP)
public interface CustomClogConfig extends Config
{
	String GROUP = "customclog";

	@ConfigItem(
		keyName = "ignorePets",
		name = "Ignore pets",
		description = "Treat pets as optional: an entry shows green once you have everything else",
		position = 1
	)
	default boolean ignorePets()
	{
		return false;
	}

	@ConfigItem(
		keyName = "ignoreJars",
		name = "Ignore jars",
		description = "Treat boss jars (Jar of ...) as optional",
		position = 2
	)
	default boolean ignoreJars()
	{
		return false;
	}

	@ConfigItem(
		keyName = "ignoreThirdAge",
		name = "Ignore 3rd age",
		description = "Treat 3rd age items as optional",
		position = 3
	)
	default boolean ignoreThirdAge()
	{
		return false;
	}

	@ConfigItem(
		keyName = "ignoreRaidCapes",
		name = "Ignore raid capes",
		description = "Treat the raid completion capes as optional: Xeric's guard to champion and the Sinhaza and Icthlarin's shrouds",
		position = 4
	)
	default boolean ignoreRaidCapes()
	{
		return false;
	}

	@ConfigItem(
		keyName = "ignoreNames",
		name = "Ignore other items",
		description = "Comma separated words. Any item whose name contains one of them is treated as optional, e.g. cape, ancient, tome",
		position = 5
	)
	default String ignoreNames()
	{
		return "";
	}

	@ConfigItem(
		keyName = "exceptions",
		name = "Exceptions",
		description = "Comma separated item names that always count, even if they would otherwise be ignored, e.g. Nid, Jar of souls",
		position = 6
	)
	default String exceptions()
	{
		return "";
	}

	@ConfigItem(
		keyName = "askToSync",
		name = "Ask to sync",
		description = "Until the plugin has read your whole log once, ask (when the collection log opens) for a sync using the collection log's Search",
		position = 7
	)
	default boolean askToSync()
	{
		return true;
	}
}
