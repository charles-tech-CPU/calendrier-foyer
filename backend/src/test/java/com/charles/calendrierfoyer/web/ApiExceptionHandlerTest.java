package com.charles.calendrierfoyer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.charles.calendrierfoyer.service.EventService;
import com.charles.calendrierfoyer.service.PersonService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/events/5");

    private EventService eventService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        eventService = mock(EventService.class);
        PersonService personService = mock(PersonService.class);
        mvc = MockMvcBuilders.standaloneSetup(new EventController(eventService), new PersonController(personService))
                .setControllerAdvice(handler)
                .build();
    }

    @Test
    void uneRessourceIntrouvableRenvoie404AvecLeMessage() {
        var response = handler.handleNotFound(new EntityNotFoundException("Evenement introuvable: 5"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).containsEntry("error", "Evenement introuvable: 5");
    }

    @Test
    void uneSaisieInvalideRenvoie400AvecLeMessage() {
        var response =
                handler.handleBadRequest(new IllegalArgumentException("L'heure de fin doit etre apres."), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("error", "L'heure de fin doit etre apres.");
    }

    @Test
    void unFichierTropLourdRenvoie413() {
        var response = handler.handleTooLarge(new MaxUploadSizeExceededException(5_000_000), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody()).containsEntry("error", "Fichier trop lourd.");
    }

    @Test
    void laRequeteEstDecriteAvecSesParametresPourLesLogs() {
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/events");
        get.setQueryString("from=2026-03-01&to=2026-03-31");

        assertThat(ApiExceptionHandler.describe(get)).isEqualTo("GET /api/events?from=2026-03-01&to=2026-03-31");
    }

    @Test
    void unIdentifiantNonNumeriqueRenvoie400() throws Exception {
        mvc.perform(get("/api/events/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Parametre 'id' invalide : abc"));
    }

    @Test
    void uneDateIllisibleRenvoie400() throws Exception {
        mvc.perform(get("/api/events").param("from", "pas-une-date").param("to", "2026-03-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Parametre 'from' invalide : pas-une-date"));
    }

    @Test
    void unParametreManquantRenvoie400() throws Exception {
        mvc.perform(get("/api/events").param("from", "2026-03-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Parametre 'to' manquant."));
    }

    @Test
    void unCorpsIncompletRenvoie400AvecLesChampsEnCause() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.startsWith("Saisie invalide : ")))
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("title")))
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("startDate")));
    }

    @Test
    void unJsonMalFormeRenvoie400SansDetailTechnique() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Requete illisible : donnees mal formees ou valeur inconnue."));
    }

    @Test
    void uneFrequenceInconnueRenvoie400() throws Exception {
        mvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"allDay\":true,\"startDate\":\"2026-03-01\","
                                + "\"recurrenceFrequency\":\"HOURLY\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unEnvoiDePhotoSansFichierRenvoie400() throws Exception {
        mvc.perform(multipart("/api/persons/1/photo").with(r -> {
                    r.setMethod("PUT");
                    return r;
                }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void uneBaseInjoignableRenvoie503() throws Exception {
        when(eventService.findById(1L)).thenThrow(new CannotCreateTransactionException("Connection refused"));

        mvc.perform(get("/api/events/1"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value(ApiExceptionHandler.DATABASE_UNAVAILABLE));
    }

    @Test
    void uneContrainteDeLaBaseVioleeRenvoie409() throws Exception {
        when(eventService.findById(1L))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates uq_person_color"));

        mvc.perform(get("/api/events/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("uq_person_color"))));
    }

    @Test
    void uneErreurInattendueRenvoie500SansTraceExposee() throws Exception {
        when(eventService.findById(any())).thenThrow(new IllegalStateException("NPE interne, ligne 42"));

        mvc.perform(get("/api/events/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value(ApiExceptionHandler.UNEXPECTED))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void uneMethodeNonSupporteeGardeSon405() throws Exception {
        mvc.perform(post("/api/events/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void uneRouteInconnueRenvoie404AvecUnMessageClair() throws Exception {
        var response = handler.handleUnexpected(
                new org.springframework.web.servlet.resource.NoResourceFoundException(
                        org.springframework.http.HttpMethod.GET, "api/nope"),
                new MockHttpServletRequest("GET", "/api/nope"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).containsEntry("error", "Adresse inconnue : /api/nope");
    }
}
