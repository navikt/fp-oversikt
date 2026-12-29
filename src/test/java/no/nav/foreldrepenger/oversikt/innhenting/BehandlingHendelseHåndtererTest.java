package no.nav.foreldrepenger.oversikt.innhenting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import no.nav.foreldrepenger.oversikt.innhenting.journalføringshendelse.HentInntektsmeldingerTask;
import no.nav.foreldrepenger.oversikt.oppgave.MinSideBeskjedInformasjonssakTask;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.hendelser.behandling.Behandlingstype;
import no.nav.vedtak.hendelser.behandling.Hendelse;
import no.nav.vedtak.hendelser.behandling.Kildesystem;
import no.nav.vedtak.hendelser.behandling.Ytelse;
import no.nav.vedtak.hendelser.behandling.v1.BehandlingHendelseV1;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;

class BehandlingHendelseHåndtererTest {

    private static final String SAKSNUMMER = "123";

    private final ProsessTaskTjeneste taskTjeneste = mock(ProsessTaskTjeneste.class);
    private final BehandlingHendelseHåndterer håndterer = new BehandlingHendelseHåndterer(taskTjeneste, "topic");

    @Test
    void mangler_søknad_på_foreldrepenger_henter_sak_og_lagrer_beskjed_om_informasjonssak_med_forsinkelse() {
        var før = LocalDateTime.now();
        håndterer.handleRecord(SAKSNUMMER, hendelse(Hendelse.MANGLERSØKNAD, Ytelse.FORELDREPENGER));

        var tasks = lagredeTasks();
        assertThat(tasks).extracting(ProsessTaskData::taskType)
            .containsExactlyInAnyOrder(TaskType.forProsessTask(HentSakTask.class), TaskType.forProsessTask(MinSideBeskjedInformasjonssakTask.class));
        var beskjedTask = tasks.stream().filter(t -> t.taskType().equals(TaskType.forProsessTask(MinSideBeskjedInformasjonssakTask.class))).findFirst().orElseThrow();
        assertThat(beskjedTask.getNesteKjøringEtter()).isAfterOrEqualTo(før.plus(MinSideBeskjedInformasjonssakTask.DELAY));
        assertThat(beskjedTask.getSaksnummer()).isEqualTo(SAKSNUMMER);
        assertThat(LocalDateTime.parse(beskjedTask.getPropertyValue(MinSideBeskjedInformasjonssakTask.HENDELSE_MOTTATT)))
            .isAfterOrEqualTo(før.truncatedTo(ChronoUnit.MILLIS));
    }

    @Test
    void mangler_søknad_på_annen_ytelse_lagrer_ikke_beskjed_om_informasjonssak() {
        håndterer.handleRecord(SAKSNUMMER, hendelse(Hendelse.MANGLERSØKNAD, Ytelse.ENGANGSTØNAD));

        assertThat(lagredeTasks()).extracting(ProsessTaskData::taskType).containsExactly(TaskType.forProsessTask(HentSakTask.class));
    }

    @Test
    void annen_hendelse_lagrer_ikke_beskjed_om_informasjonssak() {
        håndterer.handleRecord(SAKSNUMMER, hendelse(Hendelse.AKSJONSPUNKT, Ytelse.FORELDREPENGER));

        assertThat(lagredeTasks()).extracting(ProsessTaskData::taskType).containsExactly(TaskType.forProsessTask(HentSakTask.class));
    }

    @Test
    void avsluttet_hendelse_lagrer_hent_inntektsmeldinger_task_med_global_rekkefølge() {
        håndterer.handleRecord(SAKSNUMMER, hendelse(Hendelse.AVSLUTTET, Ytelse.FORELDREPENGER));

        var imTask = lagredeTasks().stream()
            .filter(t -> t.taskType().equals(TaskType.forProsessTask(HentInntektsmeldingerTask.class)))
            .findFirst()
            .orElseThrow();
        assertThat(imTask.getGruppe()).isEqualTo(HentInntektsmeldingerTask.globalRekkefølge(SAKSNUMMER));
    }

    private List<ProsessTaskData> lagredeTasks() {
        var captor = ArgumentCaptor.forClass(ProsessTaskData.class);
        verify(taskTjeneste, atLeastOnce()).lagre(captor.capture());
        return captor.getAllValues();
    }

    private static String hendelse(Hendelse hendelse, Ytelse ytelse) {
        var behandlingHendelse = new BehandlingHendelseV1.Builder()
            .medHendelse(hendelse)
            .medHendelseUuid(UUID.randomUUID())
            .medBehandlingUuid(UUID.randomUUID())
            .medKildesystem(Kildesystem.FPSAK)
            .medAktørId("1234567890123")
            .medSaksnummer(SAKSNUMMER)
            .medBehandlingstype(Behandlingstype.FØRSTEGANGS)
            .medYtelse(ytelse)
            .medTidspunkt(LocalDateTime.now())
            .build();
        return DefaultJsonMapper.toJson(behandlingHendelse);
    }
}
