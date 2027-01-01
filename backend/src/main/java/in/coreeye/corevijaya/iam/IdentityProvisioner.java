package in.coreeye.corevijaya.iam;

/**
 * Creates and controls staff login accounts in the identity provider.
 * Implemented for Keycloak; replaceable without touching access rules.
 */
public interface IdentityProvisioner {

    /** A new login account. The temporary password is shown once and must be changed at first login (with MFA set-up). */
    record ProvisionedIdentity(String subject, String temporaryPassword) {
    }

    ProvisionedIdentity create(String username, String email, String givenName, String familyName, boolean demo);

    /** Changes the name and email shown on the login account; the login id and password stay. */
    void updateDetails(String subject, String email, String givenName, String familyName);

    /** Replaces the password with a one-time one, ends the sessions at the identity provider, and returns it. */
    String resetPassword(String subject);

    void disable(String subject);

    void enable(String subject);

    void delete(String subject);

    /**
     * Required: the authenticator is asked for at every sign-in (set up at the next sign-in if missing).
     * Not required: existing authenticators are removed and sign-in needs the password only.
     */
    void setOneTimeCodeRequired(String subject, boolean required);

    /** Removes the authenticator of a lost phone; a new one is set up at the next sign-in if {@code required}. */
    default void removeAuthenticator(String subject, boolean required) {
        setOneTimeCodeRequired(subject, false);
        if (required) {
            setOneTimeCodeRequired(subject, true);
        }
    }
}
