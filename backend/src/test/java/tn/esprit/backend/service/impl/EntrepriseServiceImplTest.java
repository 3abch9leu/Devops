package tn.esprit.backend.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.backend.entity.Entreprise;
import tn.esprit.backend.repository.EntrepriseRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class EntrepriseServiceImplTest {

    private EntrepriseRepository repository;
    private EntrepriseServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(EntrepriseRepository.class);
        service = new EntrepriseServiceImpl(repository);
    }

    @Test
    void addEntrepriseSavesAndReturnsEntreprise() {
        Entreprise entreprise = new Entreprise();
        when(repository.save(entreprise)).thenReturn(entreprise);

        assertEquals(entreprise, service.addEntreprise(entreprise));
        verify(repository).save(entreprise);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void updateEntrepriseSavesAndReturnsEntreprise() {
        Entreprise entreprise = new Entreprise();
        when(repository.save(entreprise)).thenReturn(entreprise);

        assertEquals(entreprise, service.updateEntreprise(entreprise));
        verify(repository).save(entreprise);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void deleteEntrepriseDeletesById() {
        service.deleteEntreprise(7L);

        verify(repository).deleteById(7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getEntrepriseByIdReturnsFoundEntreprise() {
        Entreprise entreprise = new Entreprise();
        when(repository.findById(7L)).thenReturn(Optional.of(entreprise));

        assertEquals(entreprise, service.getEntrepriseById(7L));
        verify(repository).findById(7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getEntrepriseByIdReturnsNullWhenMissing() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertNull(service.getEntrepriseById(7L));
        verify(repository).findById(7L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getAllEntreprisesReturnsRepositoryResults() {
        List<Entreprise> entreprises = List.of(new Entreprise(), new Entreprise());
        when(repository.findAll()).thenReturn(entreprises);

        assertEquals(entreprises, service.getAllEntreprises());
        verify(repository).findAll();
        verifyNoMoreInteractions(repository);
    }
}
