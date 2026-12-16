package com.charles.calendrierfoyer.web;

import com.charles.calendrierfoyer.domain.PersonPhoto;
import com.charles.calendrierfoyer.dto.PersonCreateDto;
import com.charles.calendrierfoyer.dto.PersonDto;
import com.charles.calendrierfoyer.service.PersonService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/persons")
public class PersonController {

    private static final Logger log = LoggerFactory.getLogger(PersonController.class);

    private final PersonService personService;

    public PersonController(PersonService personService) {
        this.personService = personService;
    }

    @GetMapping
    public List<PersonDto> findAll() {
        return personService.findAll();
    }

    @GetMapping("/{id}")
    public PersonDto findById(@PathVariable Long id) {
        return personService.findById(id);
    }

    @PostMapping
    public PersonDto create(@Valid @RequestBody PersonCreateDto dto) {
        return personService.create(dto);
    }

    @PutMapping("/{id}")
    public PersonDto update(@PathVariable Long id, @Valid @RequestBody PersonCreateDto dto) {
        return personService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        personService.delete(id);
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long id) {
        PersonPhoto photo = personService.getPhoto(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getContentType()))
                .cacheControl(CacheControl.noCache())
                .body(photo.getData());
    }

    @PutMapping(path = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void uploadPhoto(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            // Envoi interrompu ou fichier temporaire illisible : la faute n'est pas a la saisie
            log.warn(
                    "Lecture impossible de la photo envoyee pour la personne {} ({} octets annonces)",
                    id,
                    file.getSize(),
                    e);
            throw new IllegalArgumentException("Impossible de lire le fichier envoye. Reessaie.", e);
        }
        personService.savePhoto(id, file.getContentType(), data);
    }

    @DeleteMapping("/{id}/photo")
    public void deletePhoto(@PathVariable Long id) {
        personService.deletePhoto(id);
    }
}
