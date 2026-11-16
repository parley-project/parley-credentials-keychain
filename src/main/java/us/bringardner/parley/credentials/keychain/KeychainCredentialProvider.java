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
 *
 *
 * ~version~V000.00.01-V000.00.00-
 */
package us.bringardner.parley.credentials.keychain;

import java.util.ArrayList;
import java.util.List;

import us.bringardner.parley.files.credentials.CredentialException;
import us.bringardner.parley.files.credentials.CredentialProvider;
import us.bringardner.parley.files.credentials.CredentialRef;
import us.bringardner.parley.files.credentials.CredentialRequest;

/**
 * {@code @keychain:SERVICE/ACCOUNT}: a secret in the operating system's keychain, which keeps
 * it encrypted and unlocked with the user's login: the macOS Keychain, the Linux Secret
 * Service (GNOME Keyring, KWallet) or the Windows Credential Manager.
 * <p>
 * The locator is split at its first '/': {@code @keychain:parley/prod-db} is service
 * "parley", account "prod-db". With no '/', the service is "parley" and the whole locator is
 * the account. A secret stored by another tool can be named the same way.
 * <p>
 * Found through {@link java.util.ServiceLoader}: putting this module on the class path is
 * enough. Where no keychain can be reached (a server with no desktop session, say) it reports
 * itself unavailable and the reason.
 * <p>
 * A keychain can't be listed, so {@link #list()} gives the names in a {@link KeychainIndex}:
 * the ones stored or removed through this provider, and ones another tool stored once they
 * have been read by name. A name whose entry turns out to be gone is dropped when it is read.
 */
public class KeychainCredentialProvider implements CredentialProvider {

	/** The service used when the locator has no '/'. */
	public static final String DEFAULT_SERVICE = "parley";

	private final KeychainStore store;
	/** The names it can list; null: none */
	private final KeychainIndex index;

	/** The system keychain, with the user's index of names ({@link KeychainIndex#system()}) */
	public KeychainCredentialProvider() {
		this(KeychainStore.system(), KeychainIndex.system());
	}

	/** For tests and other keychains: the store to use, with no index ({@link #list()} is empty). */
	public KeychainCredentialProvider(KeychainStore store) {
		this(store, null);
	}

	/**
	 * The store to use and the index of its names; a null index lists nothing.
	 * @since 2.0.0
	 */
	public KeychainCredentialProvider(KeychainStore store, KeychainIndex index) {
		this.store = store;
		this.index = index;
	}

	@Override
	public String scheme() {
		return "keychain";
	}

	@Override
	public String description() {
		return "the "+store.name();
	}

	@Override
	public boolean isAvailable() {
		return store.isAvailable();
	}

	@Override
	public String unavailableReason() {
		return store.isAvailable() ? "" : store.unavailableReason();
	}

	@Override
	public char[] resolve(CredentialRef ref, CredentialRequest request) throws CredentialException {
		String[] sa = serviceAndAccount(ref);
		String val;
		String where = "(service "+sa[0]+", account "+sa[1]+")";
		try {
			val = store.get(sa[0], sa[1]);
		} catch (KeychainStore.KeychainException e) {
			throw new CredentialException(ref, "the keychain entry "+where+" is "+e.getMessage());
		}
		if( val == null || val.isEmpty()) {
			if( index != null ) {
				index.remove(name(sa));
			}
			throw new CredentialException(ref, "not found in the keychain "+where);
		}
		if( index != null ) {
			index.add(name(sa));
		}
		return val.toCharArray();
	}

	@Override
	public boolean canStore() {
		return true;
	}

	@Override
	public void store(CredentialRef ref, char[] secret) throws CredentialException {
		if( secret == null || secret.length == 0 ) {
			throw new CredentialException(ref, "can't store an empty secret");
		}
		String[] sa = serviceAndAccount(ref);
		try {
			store.set(sa[0], sa[1], new String(secret));
		} catch (KeychainStore.KeychainException e) {
			throw new CredentialException(ref, "can't write to the keychain: "+e.getMessage());
		}
		if( index != null ) {
			index.add(name(sa));
		}
	}

	@Override
	public void remove(CredentialRef ref) throws CredentialException {
		String[] sa = serviceAndAccount(ref);
		try {
			store.delete(sa[0], sa[1]);
		} catch (KeychainStore.KeychainException e) {
			throw new CredentialException(ref, "can't remove it from the keychain: "+e.getMessage());
		} finally {
			// gone, or it couldn't be found: either way not listed any more
			if( index != null ) {
				index.remove(name(sa));
			}
		}
	}

	/**
	 * The keychain entries in the index, as references ({@code @keychain:service/account}),
	 * sorted; never their values.
	 */
	@Override
	public List<CredentialRef> list() {
		List<CredentialRef> ret = new ArrayList<>();
		if( index != null ) {
			for(String name : index.names()) {
				ret.add(new CredentialRef(scheme(), name));
			}
		}
		return ret;
	}

	/**
	 * Every listed entry (the keychain is one place for every caller), the ones named for the
	 * request's factory first ({@code parley/<factory id>/...}, such as {@code parley/sftp/tony@host}).
	 */
	@Override
	public List<CredentialRef> list(CredentialRequest request) {
		List<CredentialRef> all = list();
		if( request == null || request.factoryId() == null || request.factoryId().isBlank()) {
			return all;
		}
		String mine = DEFAULT_SERVICE+"/"+request.factoryId().trim()+"/";
		List<CredentialRef> ret = new ArrayList<>();
		List<CredentialRef> rest = new ArrayList<>();
		for(CredentialRef r : all) {
			(r.locator().startsWith(mine) ? ret : rest).add(r);
		}
		ret.addAll(rest);
		return ret;
	}

	/** The name an entry is listed under: service/account */
	private static String name(String[] serviceAndAccount) {
		return serviceAndAccount[0]+"/"+serviceAndAccount[1];
	}

	/** The service and account a reference names: split at the first '/'. */
	static String[] serviceAndAccount(CredentialRef ref) throws CredentialException {
		String loc = ref.locator();
		int slash = loc.indexOf('/');
		String service = slash < 0 ? DEFAULT_SERVICE : loc.substring(0, slash);
		String account = slash < 0 ? loc : loc.substring(slash+1);
		if( service.isEmpty() || account.isEmpty()) {
			throw new CredentialException(ref, "names no keychain entry; use @keychain:service/account");
		}
		return new String[] {service, account};
	}
}
