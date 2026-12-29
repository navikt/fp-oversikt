package no.nav.foreldrepenger.oversikt.innhenting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import no.nav.foreldrepenger.oversikt.domene.SakRepository;
import no.nav.foreldrepenger.oversikt.domene.Saksnummer;
import no.nav.foreldrepenger.oversikt.domene.inntektsmeldinger.InntektsmeldingerRepository;
import no.nav.foreldrepenger.oversikt.domene.tilbakekreving.TilbakekrevingRepository;
import no.nav.foreldrepenger.oversikt.domene.vedlegg.manglende.ManglendeVedleggRepository;
import no.nav.foreldrepenger.oversikt.innhenting.journalføringshendelse.HentInntektsmeldingerTask;
import no.nav.foreldrepenger.oversikt.innhenting.tilbakekreving.FptilbakeTjeneste;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskTjeneste;
import no.nav.vedtak.felles.prosesstask.api.TaskType;
import no.nav.vedtak.hendelser.behandling.Behandlingstype;
import no.nav.vedtak.hendelser.behandling.Hendelse;
import no.nav.vedtak.hendelser.behandling.Kildesystem;
import no.nav.vedtak.hendelser.behandling.Ytelse;
import no.nav.vedtak.hendelser.behandling.v1.BehandlingHendelseV1;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;

class BehandlingMigreringHåndtererTest {

    private static final String SAKSNUMMER = "123";

    private final ProsessTaskTjeneste taskTjeneste = mock(ProsessTaskTjeneste.class);
    private final FpsakTjeneste fpSakKlient = mock(FpsakTjeneste.class);
    private final BehandlingMigreringHåndterer håndterer = new BehandlingMigreringHåndterer(
        "topic",
        taskTjeneste,
        fpSakKlient,
        mock(FptilbakeTjeneste.class),
        mock(SakRepository.class),
        mock(InntektsmeldingerRepository.class),
        mock(TilbakekrevingRepository.class),
        mock(ManglendeVedleggRepository.class)
    );

    @Test
    void feil_ved_direkte_henting_av_inntektsmeldinger_lagrer_task_med_global_rekkefølge() {
        when(fpSakKlient.hentInntektsmeldinger(new Saksnummer(SAKSNUMMER))).thenThrow(new RuntimeException("feil"));

        håndterer.handleRecord(SAKSNUMMER, hendelse());

        var captor = ArgumentCaptor.forClass(ProsessTaskData.class);
        verify(taskTjeneste, atLeastOnce()).lagre(captor.capture());
        var imTask = captor.getAllValues().stream()
            .filter(t -> t.taskType().equals(TaskType.forProsessTask(HentInntektsmeldingerTask.class)))
            .findFirst()
            .orElseThrow();
        assertThat(imTask.getGruppe()).isEqualTo(HentInntektsmeldingerTask.globalRekkefølge(SAKSNUMMER));
    }

    private static String hendelse() {
        var behandlingHendelse = new BehandlingHendelseV1.Builder()
            .medHendelse(Hendelse.MIGRERING)
            .medHendelseUuid(UUID.randomUUID())
            .medBehandlingUuid(UUID.randomUUID())
            .medKildesystem(Kildesystem.FPSAK)
            .medAktørId("1234567890123")
            .medSaksnummer(SAKSNUMMER)
            .medBehandlingstype(Behandlingstype.FØRSTEGANGS)
            .medYtelse(Ytelse.FORELDREPENGER)
            .medTidspunkt(LocalDateTime.now())
            .build();
        return DefaultJsonMapper.toJson(behandlingHendelse);
    }
}
