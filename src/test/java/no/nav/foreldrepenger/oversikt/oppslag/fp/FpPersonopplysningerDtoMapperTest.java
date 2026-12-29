package no.nav.foreldrepenger.oversikt.oppslag.fp;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import no.nav.foreldrepenger.oversikt.arbeid.EksternArbeidsforholdDto;
import no.nav.foreldrepenger.oversikt.arbeid.SelvstendigNæringDto;
import no.nav.foreldrepenger.oversikt.arbeid.Stillingsprosent;
import no.nav.foreldrepenger.oversikt.arbeid.Virksomhetstype;
import no.nav.foreldrepenger.oversikt.oppslag.felles.Kjønn;
import no.nav.foreldrepenger.oversikt.oppslag.felles.PersonMedIdent;
import no.nav.pdl.Doedsfall;
import no.nav.pdl.Foedselsdato;
import no.nav.pdl.Kjoenn;
import no.nav.pdl.KjoennType;
import no.nav.pdl.Navn;
import no.nav.pdl.Person;
import no.nav.pdl.Sivilstand;
import no.nav.pdl.Sivilstandstype;
import no.nav.vedtak.mapper.json.DefaultJsonMapper;

class FpPersonopplysningerDtoMapperTest {

    private static final String SØKER_IDENT = "00000000000";
    private static final String BARN_IDENT = "11111111111";
    private static final String ANNENPART_IDENT = "22222222222";

    @Test
    void skal_mappe_person_til_dto() {
        var søker = lagPerson("Ola", null, "Nordmann", KjoennType.MANN, LocalDate.of(1990, 1, 15));
        søker.setSivilstand(List.of(new Sivilstand(Sivilstandstype.GIFT, null, null, null, null, null)));
        var søkerMedIdent = new PersonMedIdent(SØKER_IDENT, søker);

        var barn = lagPerson("Lille", null, "Nordmann", KjoennType.KVINNE, LocalDate.of(2023, 6, 1));
        var barnMedIdent = new PersonMedIdent(BARN_IDENT, barn);

        var annenpart = lagPerson("Kari", null, "Nordmann", KjoennType.KVINNE, LocalDate.of(1991, 3, 20));
        var annenpartMedIdent = new PersonMedIdent(ANNENPART_IDENT, annenpart);

        var arbeidsforhold = List.of(
            new EksternArbeidsforholdDto("123456789", "ORG", "Arbeidsgiver AS", new Stillingsprosent(BigDecimal.valueOf(100)), LocalDate.of(2020, 1, 1), null)
        );

        var frilansoppdrag = List.of(
            new EksternArbeidsforholdDto("987654321", "FL", "Oppdragsgiver AS", new Stillingsprosent(BigDecimal.valueOf(50)),
                LocalDate.of(2022, 1, 1), null)
        );
        var selvstendigNæring = List.of(new SelvstendigNæringDto("123456789", "Mitt foretak", Virksomhetstype.FISKE));

        var dto = FpPersonopplysningerDtoMapper.tilDto(søkerMedIdent, List.of(barnMedIdent), Map.of(BARN_IDENT, annenpartMedIdent),
            arbeidsforhold, frilansoppdrag, selvstendigNæring);

        assertThat(dto.fnr().value()).isEqualTo(SØKER_IDENT);
        assertThat(dto.fødselsdato()).isEqualTo(LocalDate.of(1990, 1, 15));
        assertThat(dto.kjønn()).isEqualTo(Kjønn.M);
        assertThat(dto.navn().fornavn()).isEqualTo("Ola");
        assertThat(dto.navn().mellomnavn()).isNull();
        assertThat(dto.navn().etternavn()).isEqualTo("Nordmann");
        assertThat(dto.erGift()).isTrue();
        assertThat(dto.arbeidsforhold()).hasSize(1);
        assertThat(dto.arbeidsforhold().getFirst().arbeidsgiverNavn()).isEqualTo("Arbeidsgiver AS");
        assertThat(dto.frilansoppdrag()).containsExactlyElementsOf(frilansoppdrag);
        assertThat(dto.selvstendigNæring()).containsExactlyElementsOf(selvstendigNæring);

        assertThat(dto.barn()).hasSize(1);
        var barnDto = dto.barn().getFirst();
        assertThat(barnDto.fnr().value()).isEqualTo(BARN_IDENT);
        assertThat(barnDto.fødselsdato()).isEqualTo(LocalDate.of(2023, 6, 1));
        assertThat(barnDto.kjønn()).isEqualTo(Kjønn.K);
        assertThat(barnDto.navn().fornavn()).isEqualTo("Lille");
        assertThat(barnDto.dødsdato()).isNull();

        assertThat(barnDto.annenPart()).isNotNull();
        assertThat(barnDto.annenPart().fnr().value()).isEqualTo(ANNENPART_IDENT);
        assertThat(barnDto.annenPart().navn().fornavn()).isEqualTo("Kari");
        assertThat(barnDto.annenPart().fødselsdato()).isEqualTo(LocalDate.of(1991, 3, 20));
    }

    @Test
    void skal_utelate_fnr_og_kjønn_i_json_for_dødfødt_barn() {
        var søker = lagPerson("Ola", null, "Nordmann", KjoennType.MANN, LocalDate.of(1990, 1, 15));
        var dødfødtBarn = new Person();
        dødfødtBarn.setFoedselsdato(List.of(new Foedselsdato("2024-01-10", null, null, null)));
        dødfødtBarn.setDoedsfall(List.of(new Doedsfall("2024-01-10", null, null)));

        var dto = FpPersonopplysningerDtoMapper.tilDto(new PersonMedIdent(SØKER_IDENT, søker), List.of(new PersonMedIdent(null, dødfødtBarn)),
            Map.of(), List.of(), List.of(), List.of());

        assertThat(dto.barn()).hasSize(1);
        var json = DefaultJsonMapper.treeFromJson(DefaultJsonMapper.toJson(dto.barn().getFirst()));
        assertThat(json).isEqualTo(DefaultJsonMapper.treeFromJson("""
            {"fødselsdato": "2024-01-10", "dødsdato": "2024-01-10"}
            """));
    }

    private static Person lagPerson(String fornavn, String mellomnavn, String etternavn, KjoennType kjønn, LocalDate fødselsdato) {
        var person = new Person();
        person.setNavn(List.of(new Navn(fornavn, mellomnavn, etternavn, null, null, null, null, null)));
        person.setKjoenn(List.of(new Kjoenn(kjønn, null, null)));
        person.setFoedselsdato(List.of(new Foedselsdato(fødselsdato.toString(), null, null, null)));
        person.setDoedsfall(List.of());
        return person;
    }
}
