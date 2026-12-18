package com.radar.fiscal.efos.application;

import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EfosImportServiceTest {
    @Test
    void parsesSatDayMonthYearDate() {
        assertEquals(LocalDate.of(2025, 12, 31), EfosImportService.parseDate("31/12/2025"));
    }

    @Test
    void parsesIsoDate() {
        assertEquals(LocalDate.of(2025, 12, 31), EfosImportService.parseDate("2025-12-31"));
    }

    @Test
    void returnsNullForBlankOrInvalidDate() {
        assertNull(EfosImportService.parseDate(" "));
        assertNull(EfosImportService.parseDate("31/02/2025"));
    }

    @Test
    void selectsPublicationDateBySatStatusAndPreservesCanonicalHashInput() {
        String csv = "aviso del SAT,,,,,,,,,,,,,,,,,,\n"
            + "segundo aviso,,,,,,,,,,,,,,,,,,\n"
            + "No,RFC,Nombre del Contribuyente,Situación del contribuyente,Número y fecha de oficio global de presunción SAT,Publicación página SAT presuntos,Número y fecha de oficio global de contribuyentes que desvirtuaron SAT,Publicación página SAT desvirtuados,Número y fecha de oficio global de definitivos SAT,Publicación página SAT definitivos,Número y fecha de oficio global de sentencia favorable SAT,Publicación página SAT sentencia favorable\n"
            + "1,AAA080808HL8,CONTRIBUYENTE,Sentencia Favorable,500 oficio fecha 01/01/2018,01/06/2018,,,,,500 oficio fecha 05/03/2019,05/03/2019\n"
            + "2,AAA091014835,CONTRIBUYENTE,Desvirtuado,500 oficio fecha 01/01/2017,01/01/2017,500 oficio fecha 13/10/2017,13/10/2017,,,,\n";
        EfosImportService service = new EfosImportService(null, null, null, new ObjectMapper());

        EfosImportService.ParsedBatch parsed = service.parse(csv.getBytes(java.nio.charset.Charset.forName("windows-1252")));

        assertEquals(2, parsed.records().size());
        assertEquals(LocalDate.of(2019, 3, 5), parsed.records().get(0).date());
        assertEquals("AAA080808HL8|CONTRIBUYENTE|Sentencia Favorable|500 oficio fecha 01/01/2018",
            parsed.records().get(0).canonical());
        assertEquals(LocalDate.of(2017, 10, 13), parsed.records().get(1).date());
    }
}