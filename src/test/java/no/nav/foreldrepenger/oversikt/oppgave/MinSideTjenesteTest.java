package no.nav.foreldrepenger.oversikt.oppgave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.MalformedURLException;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import no.nav.foreldrepenger.oversikt.domene.AktørId;
import no.nav.foreldrepenger.oversikt.domene.YtelseType;
import no.nav.foreldrepenger.oversikt.stub.DummyPersonOppslagSystemTest;
import no.nav.tms.varsel.builder.BuilderEnvironment;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;


class MinSideTjenesteTest {

    private MinSideProducer producer;
    private MinSideTjeneste tjeneste;

    @BeforeEach
    void setup() throws MalformedURLException {
        var pdl = new DummyPersonOppslagSystemTest(null, null);
        producer = mock(MinSideProducer.class);
        tjeneste = new MinSideTjeneste(pdl, null, producer, "https://www.nav.no/foreldrepenger/oversikt", "https://www.nav.no/foreldrepenger",
            "https://www.nav.no/foreldrepenger/soknad");
        BuilderEnvironment.extend(Map.of(
            "NAIS_CLUSTER_NAME", "test",
            "NAIS_NAMESPACE", "test",
            "NAIS_APP_NAME", "test"
        ));
    }

    @Test
    void skal_sende_beskjed_om_mottatt_søknad() {
        var uuidArgument = ArgumentCaptor.forClass(UUID.class);
        var jsonArgument = ArgumentCaptor.forClass(String.class);
        var aktørId = new AktørId("12345678901");
        tjeneste.sendBeskjedVedInnkommetSøknad(aktørId, YtelseType.FORELDREPENGER, true, UUID.randomUUID());

        verify(producer).send(uuidArgument.capture(), jsonArgument.capture());

        assertThat(jsonArgument.getValue()).contains("Vi mottok en søknad om endring av foreldrepenger");
    }

    @Test
    void skal_sende_beskjed_om_informasjonssak_med_lenke_til_søknad() {
        var jsonArgument = ArgumentCaptor.forClass(String.class);
        var eventId = UUID.randomUUID();
        tjeneste.sendBeskjedInformasjonssak(new AktørId("12345678901"), eventId);

        verify(producer).send(eq(eventId), jsonArgument.capture());

        var json = DefaultJsonMapper.treeFromJson(jsonArgument.getValue());
        assertThat(json.get("type").asString()).isEqualTo("beskjed");
        assertThat(json.get("varselId").asString()).isEqualTo(eventId.toString());
        assertThat(json.get("link").asString()).isEqualTo("https://www.nav.no/foreldrepenger/soknad");
        assertThat(json.get("sensitivitet").asString()).isEqualTo("substantial");
        assertThat(json.get("tekster")).hasSize(2);
        assertThat(json.get("aktivFremTil").isNull()).isFalse();
        assertThat(json.hasNonNull("eksternVarsling")).isFalse();
    }

}
