package com.customclog;

import com.google.inject.Provides;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptID;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Text;

@PluginDescriptor(
	name = "Custom Collection Log",
	description = "Choose which collection log items count for you: ignore pets, jars, 3rd age and more, and entries turn green when you have everything you care about",
	tags = {"collection log", "clog", "pets", "jars", "completion", "custom"}
)
public class CustomClogPlugin extends Plugin
{
	private static final String STORE_KEY = "knownEntries";
	private static final String OWNED_KEY = "owned";
	private static final String SYNCED_KEY = "fullySynced";
	/** Fires once for every logged item drawn by the collection log, and for every logged item when its Search is opened. */
	private static final int CLOG_ITEM_SCRIPT = 4100;
	private static final int GREEN = 0x0DC10D;
	private static final String ALL_PETS = ClogCache.ALL_PETS;

	/** The list of entries on each tab of the collection log. */
	private static final int[] LIST_TEXT = {
		InterfaceID.Collection.BOSS_TEXT,
		InterfaceID.Collection.RAID_TEXT,
		InterfaceID.Collection.CLUE_TEXT,
		InterfaceID.Collection.MINIGAME_TEXT,
		InterfaceID.Collection.OTHER_TEXT,
	};

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private CustomClogConfig config;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	private boolean asked;

	private final ClogStore store = new ClogStore();
	private final ClogCache cache = new ClogCache();

	/** Every collection log item the player has logged, as far as the plugin has seen. */
	private final Set<Integer> owned = new HashSet<>();

	/** True once the whole log has been read at once (from the collection log's Search). */
	private boolean fullySynced;

	/** Logged items seen this tick, to spot a whole-log read. */
	private int itemsSeenThisTick;

	/** Collection log items that the player's rules ignore. */
	private Set<Integer> ignoredItems = new HashSet<>();
	private final ClogRules rules = new ClogRules();
	private CustomClogPanel panel;
	private NavigationButton navButton;

	@Provides
	CustomClogConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(CustomClogConfig.class);
	}

	@Override
	protected void startUp()
	{
		store.load(configManager.getConfiguration(CustomClogConfig.GROUP, STORE_KEY));
		applyRules();
		clientThread.invoke(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				loadAccount();
			}
		});
		panel = new CustomClogPanel(configManager, config, this::forget);
		navButton = NavigationButton.builder()
			.tooltip("Custom Collection Log")
			.icon(icon())
			.priority(8)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
	}

	@Override
	protected void shutDown()
	{
		asked = false;
		owned.clear();
		fullySynced = false;
		clientToolbar.removeNavigation(navButton);
		panel = null;
		navButton = null;
		save();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!CustomClogConfig.GROUP.equals(event.getGroup()) || STORE_KEY.equals(event.getKey()))
		{
			return;
		}
		applyRules();
		if (panel != null)
		{
			panel.refresh(config);
		}
		clientThread.invoke(this::refreshLog);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			loadAccount();
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			owned.clear();
			fullySynced = false;
		}
	}

	/** Reads the log's item lists from the game data and this account's saved logged items. */
	private void loadAccount()
	{
		if (!cache.isLoaded())
		{
			cache.load(client);
		}
		owned.clear();
		String saved = configManager.getRSProfileConfiguration(CustomClogConfig.GROUP, OWNED_KEY);
		if (saved != null && !saved.isEmpty())
		{
			for (String s : saved.split(","))
			{
				try
				{
					owned.add(Integer.parseInt(s));
				}
				catch (NumberFormatException ignored)
				{
				}
			}
		}
		fullySynced = "true".equals(configManager.getRSProfileConfiguration(CustomClogConfig.GROUP, SYNCED_KEY));
		applyRules();
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (event.getScriptId() != CLOG_ITEM_SCRIPT || event.getScriptEvent() == null)
		{
			return;
		}
		Object[] args = event.getScriptEvent().getArguments();
		if (args != null && args.length > 1 && args[1] instanceof Integer)
		{
			owned.add((Integer) args[1]);
			itemsSeenThisTick++;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (itemsSeenThisTick == 0)
		{
			return;
		}
		// The whole log came through at once: everything logged is now known.
		int logged = client.getVarpValue(VarPlayerID.COLLECTION_COUNT);
		if (itemsSeenThisTick >= 100 && itemsSeenThisTick >= logged - 5)
		{
			if (!fullySynced)
			{
				client.addChatMessage(net.runelite.api.ChatMessageType.GAMEMESSAGE, "",
					"Custom Collection Log: synced " + itemsSeenThisTick + " logged items.", null);
			}
			fullySynced = true;
			configManager.setRSProfileConfiguration(CustomClogConfig.GROUP, SYNCED_KEY, "true");
		}
		itemsSeenThisTick = 0;
		saveOwned();
		refreshLog();
	}

	private void saveOwned()
	{
		StringBuilder sb = new StringBuilder();
		for (int id : owned)
		{
			if (sb.length() > 0)
			{
				sb.append(',');
			}
			sb.append(id);
		}
		configManager.setRSProfileConfiguration(CustomClogConfig.GROUP, OWNED_KEY, sb.toString());
	}

	/** Rewrites the game's "logged / total" counts (collection log title and character summary) to follow the rules. */
	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		if (!cache.isLoaded() || ignoredItems.isEmpty())
		{
			return;
		}
		Widget log = client.getWidget(InterfaceID.Collection.FRAME);
		Widget summary = client.getWidget(InterfaceID.AccountSummarySidepanel.SUMMARY_CONTENTS);
		if ((log == null || log.isHidden()) && (summary == null || summary.isHidden()))
		{
			return;
		}

		int logged = client.getVarpValue(VarPlayerID.COLLECTION_COUNT);
		int total = client.getVarpValue(VarPlayerID.COLLECTION_COUNT_MAX);
		if (total <= 0)
		{
			return;
		}
		int ignoredOwned = 0;
		for (int id : ignoredItems)
		{
			if (owned.contains(id))
			{
				ignoredOwned++;
			}
		}
		String from = logged + "/" + total;
		String to = Math.max(0, logged - ignoredOwned) + "/" + Math.max(0, total - ignoredItems.size());
		if (!from.equals(to))
		{
			replaceText(log, from, to);
			replaceText(summary, from, to);
		}
	}

	private static void replaceText(Widget w, String from, String to)
	{
		if (w == null || w.isHidden())
		{
			return;
		}
		String text = w.getText();
		if (text != null && text.contains(from))
		{
			w.setText(text.replace(from, to));
		}
		replaceText(w.getChildren(), from, to);
		replaceText(w.getStaticChildren(), from, to);
		replaceText(w.getNestedChildren(), from, to);
	}

	private static void replaceText(Widget[] widgets, String from, String to)
	{
		if (widgets == null)
		{
			return;
		}
		for (Widget w : widgets)
		{
			replaceText(w, from, to);
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() != ScriptID.COLLECTION_DRAW_LIST)
		{
			return;
		}
		learnOpenEntry();
		refreshLog();
		askToSync();
	}

	/** Until the whole log has been read once, asks once per session (when the log opens) for a sync. */
	private void askToSync()
	{
		if (asked || !config.askToSync() || fullySynced)
		{
			return;
		}
		asked = true;
		chatboxPanelManager.openTextMenuInput("Custom Collection Log needs to read your whole log once. Use Search in the collection log menu to sync it.")
			.option("OK, I'll open it", () ->
			{
			})
			.option("Don't ask again", () ->
				configManager.setConfiguration(CustomClogConfig.GROUP, "askToSync", false))
			.build();
	}

	private void applyRules()
	{
		Set<Integer> pets = new HashSet<>(store.petIds());
		pets.addAll(cache.petIds());
		rules.configure(config.ignorePets(), config.ignoreJars(), config.ignoreThirdAge(), config.ignoreRaidCapes(),
			config.ignoreNames(), config.exceptions(), pets);
		if (cache.isLoaded() && client.isClientThread())
		{
			Set<Integer> ignored = new HashSet<>();
			for (int id : cache.allItems())
			{
				if (ignored(id))
				{
					ignored.add(id);
				}
			}
			ignoredItems = ignored;
		}
		else if (cache.isLoaded())
		{
			clientThread.invoke(this::applyRules);
		}
	}

	/** Reads the entry page that is currently showing and remembers what is on it. */
	private void learnOpenEntry()
	{
		String title = openEntryTitle();
		Widget grid = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		if (title == null || grid == null || grid.getChildren() == null)
		{
			return;
		}
		Map<Integer, Boolean> items = new LinkedHashMap<>();
		for (Widget child : grid.getChildren())
		{
			if (child != null && child.getItemId() > 0)
			{
				items.put(child.getItemId(), child.getOpacity() == 0);
			}
		}
		if (items.isEmpty())
		{
			return;
		}
		if (store.record(title, items))
		{
			if (ALL_PETS.equals(title))
			{
				applyRules();
			}
			save();
		}
	}

	private String openEntryTitle()
	{
		Widget header = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		if (header == null || header.getChildren() == null || header.getChildren().length == 0)
		{
			return null;
		}
		Widget title = header.getChild(0);
		if (title == null || title.getText() == null)
		{
			return null;
		}
		String text = Text.removeTags(title.getText()).trim();
		return text.isEmpty() ? null : text;
	}

	/** Recolours the entry list and the open entry's obtained count to follow the player's rules. */
	private void refreshLog()
	{
		for (int id : LIST_TEXT)
		{
			Widget list = client.getWidget(id);
			if (list == null || list.getChildren() == null)
			{
				continue;
			}
			for (Widget row : list.getChildren())
			{
				if (row == null || row.getText() == null || row.getText().isEmpty())
				{
					continue;
				}
				String name = Text.removeTags(row.getText()).trim();
				if (isComplete(name))
				{
					row.setTextColor(GREEN);
				}
			}
		}
		hideIgnoredIcons();
		fixObtainedLine();
	}

	/** Hides the icons of ignored items on the open entry and closes the gaps they leave. */
	private void hideIgnoredIcons()
	{
		Widget grid = client.getWidget(InterfaceID.Collection.ITEMS_CONTENTS);
		if (grid == null || grid.getChildren() == null)
		{
			return;
		}
		String title = openEntryTitle();
		boolean keepAll = title == null || ALL_PETS.equals(title);
		java.util.List<Widget> icons = new java.util.ArrayList<>();
		for (Widget child : grid.getChildren())
		{
			if (child != null && child.getItemId() > 0)
			{
				icons.add(child);
			}
		}
		if (icons.isEmpty())
		{
			return;
		}
		// The set of slots never changes, so work them out from where the icons are now.
		java.util.List<int[]> slots = new java.util.ArrayList<>();
		for (Widget w : icons)
		{
			slots.add(new int[]{w.getOriginalX(), w.getOriginalY()});
		}
		slots.sort((a, b) -> a[1] != b[1] ? Integer.compare(a[1], b[1]) : Integer.compare(a[0], b[0]));
		// Icons stay in their original order because the child index never changes.
		int next = 0;
		java.util.List<Widget> hidden = new java.util.ArrayList<>();
		for (Widget w : icons)
		{
			if (!keepAll && ignored(w.getItemId()))
			{
				w.setHidden(true);
				hidden.add(w);
			}
			else
			{
				w.setHidden(false);
				w.setOriginalX(slots.get(next)[0]);
				w.setOriginalY(slots.get(next)[1]);
				next++;
			}
		}
		for (Widget w : hidden)
		{
			w.setOriginalX(slots.get(next)[0]);
			w.setOriginalY(slots.get(next)[1]);
			next++;
		}
		for (Widget w : icons)
		{
			w.revalidate();
		}
	}

	/** True when every item on the entry is owned or something the player has chosen to ignore. */
	boolean isComplete(String entry)
	{
		// Once the whole log has been read, every entry can be judged from the game's item lists.
		int[] all = cache.items(entry);
		if (fullySynced && all != null && all.length > 0)
		{
			for (int id : all)
			{
				if (!owned.contains(id) && !ignoredItems.contains(id))
				{
					return false;
				}
			}
			return true;
		}
		Map<Integer, Boolean> items = store.items(entry);
		if (items == null || items.isEmpty())
		{
			return false;
		}
		for (Map.Entry<Integer, Boolean> e : items.entrySet())
		{
			if (!e.getValue() && !ignored(e.getKey()))
			{
				return false;
			}
		}
		return true;
	}

	private boolean ignored(int itemId)
	{
		return rules.isIgnored(itemId, itemManager.getItemComposition(itemId).getName());
	}

	/** Rewrites "Obtained: x/y" on the open entry so ignored items do not count against it. */
	private void fixObtainedLine()
	{
		String title = openEntryTitle();
		Map<Integer, Boolean> items = title == null ? null : store.items(title);
		Widget header = client.getWidget(InterfaceID.Collection.HEADER_TEXT);
		if (items == null || header == null || header.getChildren() == null)
		{
			return;
		}
		int owned = 0;
		int total = 0;
		int hidden = 0;
		for (Map.Entry<Integer, Boolean> e : items.entrySet())
		{
			if (ignored(e.getKey()))
			{
				hidden++;
			}
			else if (e.getValue())
			{
				owned++;
				total++;
			}
			else
			{
				total++;
			}
		}
		if (hidden == 0 || ALL_PETS.equals(title))
		{
			return;
		}
		for (Widget w : header.getChildren())
		{
			if (w != null && w.getText() != null && Text.removeTags(w.getText()).trim().startsWith("Obtained:"))
			{
				String colour = owned == total ? "0dc10d" : "ff981f";
				w.setText("Obtained: <col=" + colour + ">" + owned + "/" + total + "</col>");
			}
		}
	}

	private void forget()
	{
		clientThread.invoke(() ->
		{
			store.clear();
			owned.clear();
			fullySynced = false;
			asked = false;
			configManager.unsetRSProfileConfiguration(CustomClogConfig.GROUP, OWNED_KEY);
			configManager.unsetRSProfileConfiguration(CustomClogConfig.GROUP, SYNCED_KEY);
			applyRules();
			save();
		});
	}

	private void save()
	{
		configManager.setConfiguration(CustomClogConfig.GROUP, STORE_KEY, store.serialize());
	}

	private static BufferedImage icon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new java.awt.Color(0x0D, 0xC1, 0x0D));
		g.fillRoundRect(1, 1, 14, 14, 4, 4);
		g.setColor(java.awt.Color.WHITE);
		g.setStroke(new java.awt.BasicStroke(2f));
		g.drawLine(4, 8, 7, 11);
		g.drawLine(7, 11, 12, 5);
		g.dispose();
		return img;
	}
}
