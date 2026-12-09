package us.bringardner.parley.credentials.keychain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

/** The index opens its preferences when it is first used, and works with none. */
class KeychainIndexTest {

	private static final String NODE = "/us/bringardner/parley/credentials/keychain/test-lazy";

	@Test
	void thePreferencesAreNotOpenedUntilTheIndexIsUsed() throws Exception {
		AtomicInteger opened = new AtomicInteger();
		Preferences node = Preferences.userRoot().node(NODE);
		try {
			KeychainIndex index = new KeychainIndex(() -> {
				opened.incrementAndGet();
				return node;
			});
			assertEquals(0, opened.get(), "making the index (or a provider) is not using it");
			index.add("svc/acct");
			assertEquals(List.of("svc/acct"), index.names());
			index.remove("svc/acct");
			assertTrue(index.names().isEmpty());
			assertEquals(1, opened.get(), "opened once");
		} finally {
			node.removeNode();
			Preferences.userRoot().flush();
		}
	}

	@Test
	void preferencesThatCantBeOpenedLeaveTheIndexEmptyAndQuiet() {
		KeychainIndex index = new KeychainIndex(() -> {
			throw new IllegalStateException("no preferences here");
		});
		index.add("svc/acct");
		index.remove("svc/acct");
		assertTrue(index.names().isEmpty());
	}
}
