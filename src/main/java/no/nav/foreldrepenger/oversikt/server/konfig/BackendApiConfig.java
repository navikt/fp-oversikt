package no.nav.foreldrepenger.oversikt.server.konfig;

import java.util.HashSet;
import java.util.Set;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import no.nav.foreldrepenger.oversikt.soknadsplan.SøknadsplanRest;
import no.nav.vedtak.server.rest.AuthenticationFilter;
import no.nav.vedtak.server.rest.FpRestJacksonFeature;
import no.nav.vedtak.server.rest.RestSecureLogFeature;

/**
 * For kall fra andre backend-apper med systembruker (Azure client credentials).
 * Ressursene kontrollerer selv hvilke systemklienter som har tilgang.
 */
@ApplicationPath(BackendApiConfig.API_URI)
public class BackendApiConfig extends Application {

    public static final String API_URI = "/backend/api";

    @Override
    public Set<Class<?>> getClasses() {
        var classes = new HashSet<>(getApplicationClasses());
        classes.add(AuthenticationFilter.class);
        classes.add(FpRestJacksonFeature.class);
        classes.add(RestSecureLogFeature.class); // Logg feil i secure log
        return Set.copyOf(classes);
    }

    static Set<Class<?>> getApplicationClasses() {
        return Set.of(SøknadsplanRest.class);
    }
}
