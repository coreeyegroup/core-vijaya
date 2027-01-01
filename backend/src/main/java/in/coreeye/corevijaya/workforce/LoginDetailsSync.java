package in.coreeye.corevijaya.workforce;

import java.util.UUID;

/** Told when a person's name or email changes, so the login account shows the same (implemented by the access module). */
public interface LoginDetailsSync {

    void detailsChanged(UUID personId, String email, String givenName, String familyName);
}
