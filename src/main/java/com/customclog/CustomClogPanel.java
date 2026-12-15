package com.customclog;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.PluginPanel;

/** Side panel with one tick box per kind of item the player wants to treat as optional. */
class CustomClogPanel extends PluginPanel
{
	private final ConfigManager configManager;
	private final Runnable onClear;
	private final JCheckBox pets = new JCheckBox("Ignore pets");
	private final JCheckBox jars = new JCheckBox("Ignore jars");
	private final JCheckBox thirdAge = new JCheckBox("Ignore 3rd age");
	private final JCheckBox raidCapes = new JCheckBox("Ignore raid capes");
	private final JTextField names = new JTextField();
	private final JTextField exceptions = new JTextField();

	CustomClogPanel(ConfigManager configManager, CustomClogConfig config, Runnable onClear)
	{
		super();
		this.configManager = configManager;
		this.onClear = onClear;
		setLayout(new BorderLayout(0, 8));
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		JPanel boxes = new JPanel(new GridLayout(0, 1, 0, 4));
		boxes.add(new JLabel("Count as complete without:"));
		boxes.add(pets);
		boxes.add(jars);
		boxes.add(thirdAge);
		boxes.add(raidCapes);
		boxes.add(new JLabel("Other (words in the name, comma separated):"));
		boxes.add(names);
		boxes.add(new JLabel("Exceptions (always count, exact names):"));
		boxes.add(exceptions);
		add(boxes, BorderLayout.NORTH);

		JPanel bottom = new JPanel(new GridLayout(0, 1, 0, 4));
		bottom.add(new JLabel("<html>Open an entry in the collection log once and it turns green in the list when it is done by your rules.</html>"));
		JButton clear = new JButton("Forget what I've opened");
		clear.addActionListener(e -> onClear.run());
		bottom.add(clear);
		add(bottom, BorderLayout.CENTER);

		pets.addActionListener(e -> set("ignorePets", pets.isSelected()));
		jars.addActionListener(e -> set("ignoreJars", jars.isSelected()));
		thirdAge.addActionListener(e -> set("ignoreThirdAge", thirdAge.isSelected()));
		raidCapes.addActionListener(e -> set("ignoreRaidCapes", raidCapes.isSelected()));
		names.addActionListener(e -> set("ignoreNames", names.getText().trim()));
		names.addFocusListener(new java.awt.event.FocusAdapter()
		{
			@Override
			public void focusLost(java.awt.event.FocusEvent e)
			{
				set("ignoreNames", names.getText().trim());
			}
		});
		exceptions.addActionListener(e -> set("exceptions", exceptions.getText().trim()));
		exceptions.addFocusListener(new java.awt.event.FocusAdapter()
		{
			@Override
			public void focusLost(java.awt.event.FocusEvent e)
			{
				set("exceptions", exceptions.getText().trim());
			}
		});
		refresh(config);
	}

	void refresh(CustomClogConfig config)
	{
		pets.setSelected(config.ignorePets());
		jars.setSelected(config.ignoreJars());
		thirdAge.setSelected(config.ignoreThirdAge());
		raidCapes.setSelected(config.ignoreRaidCapes());
		if (!names.getText().trim().equals(config.ignoreNames()))
		{
			names.setText(config.ignoreNames());
		}
		if (!exceptions.getText().trim().equals(config.exceptions()))
		{
			exceptions.setText(config.exceptions());
		}
	}

	private void set(String key, Object value)
	{
		configManager.setConfiguration(CustomClogConfig.GROUP, key, value);
	}
}
