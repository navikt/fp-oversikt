package no.nav.foreldrepenger.oversikt.konfig;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import no.nav.foreldrepenger.oversikt.oppslag.fp.FpPersonopplysningerRest;
import no.nav.foreldrepenger.oversikt.oppslag.oversikt.OversiktPersonopplysningerRest;
import no.nav.vedtak.openapi.TypegenereringOpenApiReader;

@Isolated("TypegenereringOpenApiReader endrer global tilstand i ModelConverters")
class OpenApiKontraktTest {

    @Test
    void fnr_og_kjønn_skal_være_valgfrie_for_barn_siden_dødfødte_barn_mangler_dem() {
        var openApi = new TypegenereringOpenApiReader().read(Set.of(FpPersonopplysningerRest.class, OversiktPersonopplysningerRest.class));

        assertThat(påkrevdeFelter(openApi, "FpBarnDto")).containsExactly("fødselsdato");
        assertThat(påkrevdeFelter(openApi, "OversiktBarnDto")).containsExactly("fødselsdato");
        assertThat(påkrevdeFelter(openApi, "AnnenForelderDto")).contains("fnr");
        assertThat(påkrevdeFelter(openApi, "FpPersonopplysningerDto")).contains("fnr", "kjønn");
        assertThat(påkrevdeFelter(openApi, "OversiktPersonopplysningerDto")).contains("fnr");
    }

    private static List<String> påkrevdeFelter(OpenAPI openApi, String dtoNavn) {
        var skjemaer = openApi.getComponents().getSchemas().entrySet().stream()
            .filter(skjema -> skjema.getKey().matches(".*[.$]" + dtoNavn))
            .toList();
        assertThat(skjemaer).hasSize(1);
        Schema<?> skjema = skjemaer.getFirst().getValue();
        return skjema.getRequired();
    }
}
