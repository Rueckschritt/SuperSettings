package de.supersettings.gametest;

import static de.supersettings.gametest.TestUtil.check;

import de.supersettings.SuperSettings;
import de.supersettings.client.ClientState;
import de.supersettings.net.Payloads;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Echter Server, Beitritt ohne Mod, mit anderer Version und mit passender Version. */
public class JoinClientTest implements FabricClientGameTest {
	/** So meldet sich eine künftige, unpassende Version. */
	private record Future() implements CustomPacketPayload {
		static final Type<Future> TYPE = new Type<>(SuperSettings.id("present_v99"));
		static final StreamCodec<ByteBuf, Future> CODEC = StreamCodec.unit(new Future());

		@Override
		public Type<Future> type() {
			return TYPE;
		}
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		PayloadTypeRegistry.clientboundConfiguration().register(Future.TYPE, Future.CODEC);
		try (TestDedicatedServerContext server = ctx.worldBuilder().createServer()) {
			int port = server.computeOnServer(s -> s.getPort());
			// Fabric-Client ohne SuperSettings
			ctx.runOnClient(mc -> ClientConfigurationNetworking.unregisterGlobalReceiver(Payloads.Present.TYPE));
			String text = refused(ctx, port, "join-01-missing");
			check(text.contains("needs the mod SuperSettings " + SuperSettings.version()) && text.contains("not have it installed"), "Meldung ohne Mod: " + text);

			ctx.runOnClient(mc -> {
				mc.options.languageCode = "de_de";
				mc.options.broadcastOptions();
			});
			text = refused(ctx, port, "join-02-missing-de");
			check(text.contains("Dieser Server braucht die Mod SuperSettings"), "Deutsche Meldung: " + text);
			ctx.runOnClient(mc -> mc.options.languageCode = "en_us");

			// Andere Version
			ctx.runOnClient(mc -> ClientConfigurationNetworking.registerGlobalReceiver(Future.TYPE, (p, c) -> { }));
			text = refused(ctx, port, "join-03-version");
			check(text.contains("different version"), "Meldung bei anderer Version: " + text);
			ctx.runOnClient(mc -> ClientConfigurationNetworking.unregisterGlobalReceiver(Future.TYPE));

			// Passende Version: ganz normal beitreten
			ctx.runOnClient(mc -> ClientConfigurationNetworking.registerGlobalReceiver(Payloads.Present.TYPE, (p, c) -> { }));
			try (var connection = server.connect()) {
				ctx.waitFor(mc -> ClientState.data != null && ClientState.server != null, 100);
				check(ctx.computeOnClient(mc -> !ClientState.data.canEdit()), "Gast darf auf dem Server ändern");
				ctx.waitTicks(10);
			}
			System.out.println("[Test] Beitritt geprüft");
		}
	}

	private static String refused(ClientGameTestContext ctx, int port, String shot) {
		ctx.runOnClient(mc -> ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString("localhost:" + port),
				new ServerData("Test", "localhost:" + port, ServerData.Type.OTHER), false, null));
		ctx.waitFor(mc -> mc.gui.screen() instanceof DisconnectedScreen, 600);
		ctx.waitTicks(3);
		ctx.takeScreenshot(shot);
		return ctx.computeOnClient(mc -> {
			try {
				var f = DisconnectedScreen.class.getDeclaredField("details");
				f.setAccessible(true);
				return ((DisconnectionDetails) f.get(mc.gui.screen())).reason().getString();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}
}
