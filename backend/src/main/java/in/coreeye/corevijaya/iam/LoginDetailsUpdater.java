package in.coreeye.corevijaya.iam;

import java.util.UUID;

import in.coreeye.corevijaya.workforce.LoginDetailsSync;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Keeps the name and email of the login account equal to the staff record. The login id never changes. */
@Component
class LoginDetailsUpdater implements LoginDetailsSync {

    private final JdbcClient jdbc;
    private final IdentityProvisioner provisioner;

    LoginDetailsUpdater(JdbcClient jdbc, IdentityProvisioner provisioner) {
        this.jdbc = jdbc;
        this.provisioner = provisioner;
    }

    @Override
    public void detailsChanged(UUID personId, String email, String givenName, String familyName) {
        jdbc.sql("select li.subject from iam.login_identity li join iam.user_account u on u.id = li.user_id where u.person_id = :p")
                .param("p", personId).query(String.class).optional()
                .ifPresent(subject -> provisioner.updateDetails(subject, email, givenName, familyName));
    }
}
