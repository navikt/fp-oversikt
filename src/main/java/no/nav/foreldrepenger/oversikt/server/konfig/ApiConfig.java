package no.nav.foreldrepenger.oversikt.server.konfig;

import java.util.HashSet;
import java.util.Set;

import io.swagger.v3.rest.integration.resources.OpenApiResource;
import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;
import no.nav.foreldrepenger.konfig.Environment;
import no.nav.foreldrepenger.oversikt.arbeid.ArbeidRest;
import no.nav.foreldrepenger.oversikt.arkiv.DokumentRest;
import no.nav.foreldrepenger.oversikt.innhenting.inntektsmelding.InntektsmeldingRest;
import no.nav.foreldrepenger.oversikt.oppgave.OppgaveRest;
import no.nav.foreldrepenger.oversikt.oppslag.es.EsPersonopplysningerRest;
import no.nav.foreldrepenger.oversikt.oppslag.fp.FpPersonopplysningerRest;
import no.nav.foreldrepenger.oversikt.oppslag.oversikt.OversiktPersonopplysningerRest;
import no.nav.foreldrepenger.oversikt.oppslag.svp.SvpPersonopplysningerRest;
import no.nav.foreldrepenger.oversikt.saker.SakerRest;
import no.nav.foreldrepenger.oversikt.tidslinje.TidslinjeRest;
import no.nav.foreldrepenger.oversikt.uttaksplan.UttaksplanRest;
import no.nav.vedtak.openapi.OpenApiUtils;
import no.nav.vedtak.openapi.TypegenereringOpenApiReader;
import no.nav.vedtak.server.rest.AuthenticationFilter;
import no.nav.vedtak.server.rest.FpRestJacksonFeature;
import no.nav.vedtak.server.rest.RestSecureLogFeature;

@ApplicationPath(ApiConfig.API_URI)
public class ApiConfig extends Application {

    public static final String API_URI = "/api";
    private static final Environment ENV = Environment.current();

    public ApiConfig() {
        if (!ENV.isProd()) {
            var contextPath = ENV.getProperty("context.path", "/fpoversikt");
            OpenApiUtils.openApiConfigFor("FPOVERSIKT Forvaltning - saksoversikt", contextPath, this)
                .readerClass(TypegenereringOpenApiReader.class)
                .registerClasses(getApplicationClasses())
                .buildOpenApiContext();
        }
    }

    @Override
    public Set<Class<?>> getClasses() {
        var classes = new HashSet<>(getApplicationClasses());
        classes.add(AuthenticationFilter.class);
        classes.add(FpRestJacksonFeature.class);
        classes.add(RestSecureLogFeature.class); // Logg feil i secure log
        if (!ENV.isProd()) {
            classes.add(OpenApiResource.class);
        }
        return Set.copyOf(classes);
    }

    private static Set<Class<?>> getApplicationClasses() {
        return Set.of(
            DokumentRest.class,
            TidslinjeRest.class,
            EsPersonopplysningerRest.class,
            FpPersonopplysningerRest.class,
            SvpPersonopplysningerRest.class,
            OversiktPersonopplysningerRest.class,
            InntektsmeldingRest.class,
            OppgaveRest.class,
            SakerRest.class,
            UttaksplanRest.class,
            ArbeidRest.class
        );
    }
}
