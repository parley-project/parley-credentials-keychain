/**
 * <PRE>
 *
 * Copyright Tony Bringarder 1998, 2026 <A href="http://bringardner.com/tony">Tony Bringardner</A>
 *
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       <A href="http://www.apache.org/licenses/LICENSE-2.0">http://www.apache.org/licenses/LICENSE-2.0</A>
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *  </PRE>
 *
 *
 *	@author Tony Bringardner
 */
package us.bringardner.parley.credentials.keychain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.function.Supplier;
import java.util.prefs.Preferences;

/**
 * The names of the keychain entries Parley knows about, since a keychain can't be listed: the
 * ones stored through {@link KeychainCredentialProvider}, and ones another tool stored once
 * they have been read by name. Only names ({@code service/account}) are kept, never a secret.
 * <p>
 * Kept in Java preferences, one key per name: the key is the name's SHA-256 (a preferences key
 * is at most 80 characters, and a name such as {@code git/https://host/x} can be longer), the
 * value the name. A failure to read or write the preferences is ignored: the index is only
 * there so the names can be listed.
 * @since 2.0.0
 */
public class KeychainIndex {

	/** Where {@link #system()} keeps the names */
	public static final String NODE = "/us/bringardner/parley/credentials/keychain/names";

	private final Supplier<Preferences> source;
	private Preferences opened;

	/** The names kept in node */
	public KeychainIndex(Preferences node) {
		this(() -> node);
	}

	/**
	 * The names kept in the node the source gives, which is asked for when the index is first used, not when it is made:
	 * a program that only loads the keychain provider (every provider is made when the credential providers are listed)
	 * never touches the preferences, so a server user with no home folder gets no warning about them.
	 */
	public KeychainIndex(Supplier<Preferences> source) {
		this.source = source;
	}

	/** The user's index ({@link #NODE}); the preferences are opened when it is first used */
	public static KeychainIndex system() {
		return new KeychainIndex(() -> Preferences.userRoot().node(NODE));
	}

	/** The node, opened on first use; null when it can't be opened (the index is then empty and nothing is listed) */
	private Preferences node() {
		if( opened == null ) {
			try {
				opened = source.get();
			} catch (RuntimeException e) {
				return null;
			}
		}
		return opened;
	}

	/** Adds a name ({@code service/account}) if it isn't there. */
	public synchronized void add(String name) {
		Preferences node = node();
		if( node == null ) {
			return;
		}
		try {
			String key = key(name);
			if( !name.equals(node.get(key, null))) {
				node.put(key, name);
				node.flush();
			}
		} catch (BackingStoreException | IllegalArgumentException | IllegalStateException e) {
			// not listed
		}
	}

	/** Removes a name, if it's there. */
	public synchronized void remove(String name) {
		Preferences node = node();
		if( node == null ) {
			return;
		}
		try {
			String key = key(name);
			if( node.get(key, null) != null ) {
				node.remove(key);
				node.flush();
			}
		} catch (BackingStoreException | IllegalArgumentException | IllegalStateException e) {
			// left listed
		}
	}

	/** The names, sorted; empty if they can't be read. */
	public synchronized List<String> names() {
		List<String> ret = new ArrayList<>();
		Preferences node = node();
		if( node == null ) {
			return ret;
		}
		try {
			for(String key : node.keys()) {
				String name = node.get(key, null);
				if( name != null && !name.isEmpty()) {
					ret.add(name);
				}
			}
		} catch (BackingStoreException | IllegalStateException e) {
			// none
		}
		ret.sort(null);
		return ret;
	}

	/** The key for name: its SHA-256 in hex (64 characters). */
	static String key(String name) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8));
			StringBuilder buf = new StringBuilder(hash.length*2);
			for(byte b : hash) {
				buf.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
			}
			return buf.toString();
		} catch (NoSuchAlgorithmException e) {
			// every JVM has SHA-256
			throw new IllegalStateException(e);
		}
	}
}
