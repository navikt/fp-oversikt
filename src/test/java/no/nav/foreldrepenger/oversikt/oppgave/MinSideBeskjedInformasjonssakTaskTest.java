package no.nav.foreldrepenger.oversikt.oppgave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import no.nav.foreldrepenger.oversikt.domene.Aksjonspunkt;
import no.nav.foreldrepenger.oversikt.domene.AktørId;
import no.nav.foreldrepenger.oversikt.domene.Sak;
import no.nav.foreldrepenger.oversikt.domene.Saksnummer;
import no.nav.foreldrepenger.oversikt.domene.SøknadStatus;
import no.nav.foreldrepenger.oversikt.domene.es.SakES0;
import no.nav.foreldrepenger.oversikt.domene.fp.BrukerRolle;
import no.nav.foreldrepenger.oversikt.domene.fp.Dekningsgrad;
import no.nav.foreldrepenger.oversikt.domene.fp.FpSøknad;
import no.nav.foreldrepenger.oversikt.domene.fp.SakFP0;
import no.nav.foreldrepenger.oversikt.stub.RepositoryStub;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.TaskType;

class MinSideBeskjedInformasjonssakTaskTest {

    private static final Aksjonspunkt VENT_SØKNAD_INFOBREV = new Aksjonspunkt(Aksjonspunkt.Type.VENT_SØKNAD,
        Aksjonspunkt.Venteårsak.SENDT_INFORMASJONSBREV, LocalDateTime.now().plusWeeks(4));

    private final RepositoryStub sakRepository = new RepositoryStub();
    private final MinSideTjeneste minSideTjeneste = mock(MinSideTjeneste.class);

    @Test
    void sender_beskjed_til_eier_av_sak_som_venter_på_søknad_etter_informasjonsbrev() {
        var sak = lagSak(BrukerRolle.UKJENT, false, Set.of(VENT_SØKNAD_INFOBREV), Set.of());

        kjørTask(sak);

        verify(minSideTjeneste).sendBeskjedInformasjonssak(eq(sak.aktørId()), eq(MinSideBeskjedInformasjonssakTask.eventId(sak.saksnummer())));
    }

    @Test
    void sender_beskjed_uavhengig_av_rolle() {
        for (var rolle : BrukerRolle.values()) {
            assertThat(MinSideBeskjedInformasjonssakTask.venterPåSøknadEtterInformasjonsbrev(
                lagSak(rolle, false, Set.of(VENT_SØKNAD_INFOBREV), Set.of()))).as(rolle.name()).isTrue();
        }
    }

    @Test
    void sender_ikke_beskjed_hvis_saken_venter_på_søknad_av_annen_årsak() {
        // F.eks. sak opprettet av inntektsmelding før søknad
        var annenVent = new Aksjonspunkt(Aksjonspunkt.Type.VENT_SØKNAD, null, LocalDateTime.now().plusWeeks(4));
        var sak = lagSak(BrukerRolle.FAR, false, Set.of(annenVent), Set.of());

        kjørTask(sak);

        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void sender_ikke_beskjed_hvis_saken_ikke_venter() {
        var sak = lagSak(BrukerRolle.FAR, false, Set.of(), Set.of());

        kjørTask(sak);

        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void sender_ikke_beskjed_hvis_søknad_er_mottatt() {
        var søknad = new FpSøknad(SøknadStatus.MOTTATT, LocalDateTime.now(), Set.of(), Dekningsgrad.HUNDRE, false);
        var sak = lagSak(BrukerRolle.FAR, false, Set.of(VENT_SØKNAD_INFOBREV), Set.of(søknad));

        kjørTask(sak);

        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void sender_ikke_beskjed_hvis_saken_er_avsluttet() {
        var sak = lagSak(BrukerRolle.FAR, true, Set.of(VENT_SØKNAD_INFOBREV), Set.of());

        kjørTask(sak);

        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void sender_ikke_beskjed_for_annen_ytelse_enn_foreldrepenger() {
        var sak = new SakES0(Saksnummer.dummy(), AktørId.dummy(), false, null, Set.of(VENT_SØKNAD_INFOBREV), Set.of(), Set.of(),
            LocalDateTime.now());

        assertThat(MinSideBeskjedInformasjonssakTask.venterPåSøknadEtterInformasjonsbrev(sak)).isFalse();
    }

    @Test
    void feiler_hvis_saken_ikke_er_oppdatert_etter_hendelsen() {
        var sak = lagSak(BrukerRolle.FAR, false, Set.of(VENT_SØKNAD_INFOBREV), Set.of());
        sakRepository.lagre(sak);
        var data = taskData(sak, sak.oppdatertTidspunkt().plusSeconds(1));
        var task = new MinSideBeskjedInformasjonssakTask(minSideTjeneste, sakRepository);

        assertThatThrownBy(() -> task.doTask(data)).isInstanceOf(IllegalStateException.class);
        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void feiler_hvis_saken_ikke_er_lagret() {
        var sak = lagSak(BrukerRolle.FAR, false, Set.of(VENT_SØKNAD_INFOBREV), Set.of());
        var data = taskData(sak, LocalDateTime.now());
        var task = new MinSideBeskjedInformasjonssakTask(minSideTjeneste, sakRepository);

        assertThatThrownBy(() -> task.doTask(data)).isInstanceOf(RuntimeException.class);
        verify(minSideTjeneste, never()).sendBeskjedInformasjonssak(any(), any(UUID.class));
    }

    @Test
    void samme_saksnummer_gir_samme_eventId() {
        var saksnummer = new Saksnummer("123");

        assertThat(MinSideBeskjedInformasjonssakTask.eventId(saksnummer))
            .isEqualTo(MinSideBeskjedInformasjonssakTask.eventId(new Saksnummer("123")))
            .isNotEqualTo(MinSideBeskjedInformasjonssakTask.eventId(new Saksnummer("124")));
    }

    private void kjørTask(Sak sak) {
        sakRepository.lagre(sak);
        var task = new MinSideBeskjedInformasjonssakTask(minSideTjeneste, sakRepository);
        task.doTask(taskData(sak, sak.oppdatertTidspunkt().minusSeconds(1)));
    }

    private static ProsessTaskData taskData(Sak sak, LocalDateTime hendelseMottatt) {
        var data = ProsessTaskData.forTaskType(TaskType.forProsessTask(MinSideBeskjedInformasjonssakTask.class));
        data.setSaksnummer(sak.saksnummer().value());
        data.setProperty(MinSideBeskjedInformasjonssakTask.HENDELSE_MOTTATT, hendelseMottatt.toString());
        return data;
    }

    private static SakFP0 lagSak(BrukerRolle rolle, boolean avsluttet, Set<Aksjonspunkt> aksjonspunkt, Set<FpSøknad> søknader) {
        return new SakFP0(Saksnummer.dummy(), AktørId.dummy(), avsluttet, Set.of(), AktørId.dummy(), null, aksjonspunkt, søknader, rolle,
            Set.of(), null, false, LocalDateTime.now());
    }
}
