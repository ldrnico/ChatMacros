package de.melonengolemm.chatmacros.test;

import com.mojang.blaze3d.platform.InputConstants;
import de.melonengolemm.chatmacros.Durations;
import de.melonengolemm.chatmacros.HudConfigScreen;
import de.melonengolemm.chatmacros.MacroConfig;
import de.melonengolemm.chatmacros.MacroConfig.Macro;
import de.melonengolemm.chatmacros.MacroEditScreen;
import de.melonengolemm.chatmacros.MacroManager;
import de.melonengolemm.chatmacros.MacroScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ConfirmScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class ChatMacrosClientTest implements FabricClientGameTest {
	private static final Logger LOG = LoggerFactory.getLogger("chatmacros-test");

	private static void check(boolean cond, String msg) {
		if (!cond) {
			throw new AssertionError("Test fehlgeschlagen: " + msg);
		}
		LOG.info("[TEST] {}: OK", msg);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		check(Durations.parse("") == 0, "Durations leer");
		check(Durations.parse("30") == 1800, "Durations 30 -> 30m");
		check(Durations.parse("1h 30m") == 5400, "Durations 1h 30m");
		check(Durations.parse("abc") == -1, "Durations ungueltig");

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			context.waitTicks(40);

			context.runOnClient(mc -> {
				MacroConfig.macros().clear();
				Macro ad = new Macro("Werbung",
						"&#3436CF&lᴇ&#3B3FD6&lɪ&#4248DC&lɢ&#3E41D8&lᴇ&#3A39D4&lɴ&#3263C9&lᴛ&#3358CA&lᴜ&#334DCB&lᴍ &7| &5Verkaufe &aItems &lam Spawn!");
				ad.cooldownSeconds = 30 * 60;
				ad.lastSent = System.currentTimeMillis() - 12 * 60 * 1000;
				ad.autoIntervalSeconds = 30 * 60;
				ad.autoActive = true;
				MacroConfig.macros().add(ad);

				Macro spawn = new Macro("Spawn", "/spawn");
				spawn.lastSent = System.currentTimeMillis() - 3 * 60 * 1000;
				MacroConfig.macros().add(spawn);

				Macro hallo = new Macro("&dHallo", "&5Hallo &ezusammen!");
				hallo.autoIntervalSeconds = 10;
				MacroConfig.macros().add(hallo);

				Macro tp = new Macro("", "/tpa Freund");
				tp.cooldownSeconds = 60;
				MacroConfig.macros().add(tp);
				MacroConfig.save();
			});

			List<String> order = context.computeOnClient(mc ->
					MacroConfig.sortedMacros("").stream().map(Macro::displayLabel).toList());
			check(order.equals(List.of("Spawn", "Werbung", "&dHallo", "/tpa Freund")), "Sortierung");

			KeyMapping openKey = context.computeOnClient(mc -> KeyMapping.get("key.chatmacros.open"));
			context.getInput().pressKey(openKey);
			context.waitForScreen(MacroScreen.class);
			context.waitTicks(3);
			context.takeScreenshot("20-main-auto-btn");

			// HUD-Editor öffnen, per echtem Maus-Drag verschieben & Größe ändern
			context.clickScreenButton("Customize HUD");
			context.waitForScreen(HudConfigScreen.class);
			context.waitTicks(3);
			int startX = context.computeOnClient(mc -> MacroConfig.settings().hudX);
			int startY = context.computeOnClient(mc -> MacroConfig.settings().hudY);
			double guiScale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
			context.getInput().setCursorPos((startX + 20) * guiScale, (startY + 15) * guiScale);
			context.waitTicks(1);
			context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(1);
			context.getInput().setCursorPos((startX + 80) * guiScale, (startY + 55) * guiScale);
			context.waitTicks(2);
			context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			int draggedX = context.computeOnClient(mc -> MacroConfig.settings().hudX);
			int draggedY = context.computeOnClient(mc -> MacroConfig.settings().hudY);
			check(draggedX > startX + 30 && draggedY > startY + 20,
					"HUD per Drag & Drop verschoben (" + startX + "," + startY + " -> " + draggedX + "," + draggedY + ")");

			context.clickScreenButton("+");
			context.clickScreenButton("+");
			context.waitTicks(3);
			context.takeScreenshot("21-hud-editor");
			check(Math.abs(context.computeOnClient(mc -> MacroConfig.settings().hudScale) - 1.2f) < 0.01f,
					"HUD-Groesse auf 120% geaendert");
			context.clickScreenButton("Done");
			context.waitForScreen(MacroScreen.class);

			// Config-Persistenz für HUD-Position & -Größe
			context.runOnClient(mc -> MacroConfig.load());
			check(context.computeOnClient(mc -> MacroConfig.settings().hudX == draggedX
					&& MacroConfig.settings().hudY == draggedY
					&& Math.abs(MacroConfig.settings().hudScale - 1.2f) < 0.01f),
					"HUD-Einstellungen gespeichert & geladen");

			// Bearbeiten + Löschen (Typ wird automatisch an "/" erkannt)
			context.clickScreenButton("+ New Macro");
			context.waitForScreen(MacroEditScreen.class);
			context.getInput().typeChars("Shop");
			context.getInput().pressKey(InputConstants.KEY_TAB);
			context.getInput().typeChars("/warp shop");
			context.waitTicks(2);
			context.takeScreenshot("23-editor-autotype");
			context.clickScreenButton("Save");
			context.waitForScreen(MacroScreen.class);
			check(context.computeOnClient(mc -> MacroConfig.macros().getLast().isCommand()
					&& MacroConfig.macros().getLast().message.equals("/warp shop")),
					"Command automatisch an / erkannt");

			context.runOnClient(mc -> {
				Macro shop = MacroConfig.macros().getLast();
				mc.gui.setScreen(new MacroEditScreen(mc.gui.screen(), shop));
			});
			context.waitForScreen(MacroEditScreen.class);
			context.clickScreenButton("Delete");
			context.waitForScreen(ConfirmScreen.class);
			context.clickScreenButton("Delete");
			context.waitForScreen(MacroScreen.class);
			check(context.computeOnClient(mc -> MacroConfig.macros().stream().noneMatch(m -> m.label.equals("Shop"))),
					"Makro geloescht");

			// Senden -> Menü bleibt offen
			context.runOnClient(mc -> MacroManager.requestSend(MacroConfig.macros().get(2), mc.gui.screen()));
			context.waitTicks(2);
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof MacroScreen), "Menue bleibt offen");

			context.clickScreenButton("Done");
			context.waitForScreen(null);
			context.waitTicks(3);
			context.takeScreenshot("22-hud-scaled");

			// Rebind auf Z
			context.runOnClient(mc -> {
				openKey.setKey(InputConstants.getKey("key.keyboard.z"));
				KeyMapping.resetMapping();
			});
			context.getInput().pressKey(InputConstants.getKey("key.keyboard.z"));
			context.waitForScreen(MacroScreen.class);
			check(true, "Rebind auf Z");
			context.runOnClient(mc -> mc.gui.setScreen(null));

			LOG.info("[TEST] ALLES BESTANDEN");
		}
	}
}
