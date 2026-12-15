package no.nav.foreldrepenger.oversikt.oppgave;

import static no.nav.foreldrepenger.oversikt.oppgave.MinSideBeskjedInformasjonssakTask.TASK_TYPE;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import no.nav.foreldrepenger.oversikt.domene.Aksjonspunkt;
import no.nav.foreldrepenger.oversikt.domene.Sak;
import no.nav.foreldrepenger.oversikt.domene.SakRepository;
import no.nav.foreldrepenger.oversikt.domene.Saksnummer;
import no.nav.foreldrepenger.oversikt.domene.fp.ForeldrepengerSak;
import no.nav.vedtak.felles.prosesstask.api.ProsessTask;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskData;
import no.nav.vedtak.felles.prosesstask.api.ProsessTaskHandler;

/**
 * Sender beskjed på Min side til eieren av en informasjonssak. fp-sak oppretter informasjonssaken for den andre forelderen
 * når mors uttak nærmer seg slutten, sender informasjonsbrev og setter behandlingen på vent i påvente av søknad.
 */
@ApplicationScoped
@ProsessTask(value = TASK_TYPE, prioritet = 3)
public class MinSideBeskjedInformasjonssakTask implements ProsessTaskHandler {

    public static final String TASK_TYPE = "dittnav.beskjed.informasjonssak";
    public static final String HENDELSE_MOTTATT = "hendelseMottatt";
    public static final Duration DELAY = Duration.ofSeconds(30);

    private static final Logger LOG = LoggerFactory.getLogger(MinSideBeskjedInformasjonssakTask.class);

    private MinSideTjeneste minSideTjeneste;
    private SakRepository sakRepository;

    @Inject
    MinSideBeskjedInformasjonssakTask(MinSideTjeneste minSideTjeneste, SakRepository sakRepository) {
        this.minSideTjeneste = minSideTjeneste;
        this.sakRepository = sakRepository;
    }

    MinSideBeskjedInformasjonssakTask() {
        // CDI
    }

    @Override
    public void doTask(ProsessTaskData data) {
        var sak = sakRepository.hentFor(new Saksnummer(data.getSaksnummer()));
        var saksnummer = sak.saksnummer();
        var hendelseMottatt = LocalDateTime.parse(data.getPropertyValue(HENDELSE_MOTTATT));
        if (sak.oppdatertTidspunkt().isBefore(hendelseMottatt)) {
            throw new IllegalStateException("Sak " + saksnummer.value() + " er ikke oppdatert etter hendelsen. Prøver igjen senere");
        }
        if (!venterPåSøknadEtterInformasjonsbrev(sak)) {
            LOG.info("Sendte ikke beskjed for sak {}. Saken venter ikke på søknad etter informasjonsbrev", saksnummer.value());
            return;
        }
        // TODO: avklar om saker som lå på vent før lansering skal få beskjed. De får det ved neste MANGLERSØKNAD-hendelse, typisk påminnelse.
        var eventId = eventId(saksnummer);
        minSideTjeneste.sendBeskjedInformasjonssak(sak.aktørId(), eventId);
        LOG.info("Beskjed om informasjonssak er sendt for saksnummer {}", saksnummer.value());
    }

    /**
     * HentSakTask setter oppdatertTidspunkt når den lagrer saken. Er saken oppdatert før hendelseMottatt, har den ikke kjørt ennå.
     */
    public static ProsessTaskData opprettTask(UUID hendelseUuid, Saksnummer saksnummer) {
        var nå = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        var task = ProsessTaskData.forProsessTask(MinSideBeskjedInformasjonssakTask.class);
        task.setCallId(hendelseUuid.toString());
        task.setSaksnummer(saksnummer.value());
        task.setProperty(HENDELSE_MOTTATT, nå.toString());
        task.setNesteKjøringEtter(nå.plus(DELAY));
        return task;
    }

    static boolean venterPåSøknadEtterInformasjonsbrev(Sak sak) {
        if (!(sak instanceof ForeldrepengerSak fpSak) || fpSak.avsluttet() || fpSak.harSøknad()) {
            return false;
        }
        var aksjonspunkt = fpSak.aksjonspunkt();
        return aksjonspunkt != null && aksjonspunkt.stream()
            .anyMatch(a -> a.type() == Aksjonspunkt.Type.VENT_SØKNAD && a.venteårsak() == Aksjonspunkt.Venteårsak.SENDT_INFORMASJONSBREV);
    }

    static UUID eventId(Saksnummer saksnummer) {
        // Samme saksnummer gir samme varselId, slik at hver sak får maks én beskjed
        var nøkkel = saksnummer.value() + "beskjedInformasjonssak";
        return UUID.nameUUIDFromBytes(nøkkel.getBytes(StandardCharsets.UTF_8));
    }
}
