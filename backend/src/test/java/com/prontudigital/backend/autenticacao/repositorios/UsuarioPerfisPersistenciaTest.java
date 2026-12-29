package com.prontudigital.backend.autenticacao.repositorios;

import com.prontudigital.backend.autenticacao.dto.UsuarioDTO;
import com.prontudigital.backend.autenticacao.entidades.Perfil;
import com.prontudigital.backend.autenticacao.entidades.Usuario;
import com.prontudigital.backend.autenticacao.servicos.impl.UsuarioServiceImpl;
import com.prontudigital.backend.compartilhado.armazenamento.ArmazenamentoService;
import com.prontudigital.backend.autenticacao.seguranca.UsuarioContexto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * PUT /api/usuarios/{id} contra um banco de verdade: os perfis sao regravados
 * na mesma transacao, o que o teste unitario com mocks nao exercita.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import(UsuarioServiceImpl.class)
@DisplayName("UsuarioServiceImpl.atualizar() - perfis no banco")
class UsuarioPerfisPersistenciaTest {

    @Autowired private UsuarioServiceImpl service;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private TestEntityManager em;

    @MockitoBean private PasswordEncoder passwordEncoder;
    @MockitoBean private ArmazenamentoService armazenamentoService;
    @MockitoBean private UsuarioContexto usuarioContexto;

    private Long usuarioId;

    @BeforeEach
    void preparar() {
        Perfil paciente = em.persist(Perfil.builder().nome("PACIENTE").build());
        em.persist(Perfil.builder().nome("PROFISSIONAL").build());
        Usuario usuario = em.persistAndFlush(Usuario.builder()
                .nomeCompleto("Usuario 3").username("pac_77777777777").senhaHash("x").build());
        usuario.adicionarPerfil(paciente);
        em.flush();
        em.clear();
        usuarioId = usuario.getId();
    }

    private UsuarioDTO edicao(Set<String> perfis) {
        return UsuarioDTO.builder()
                .nomeCompleto("Usuario 3 editado").username("pac_77777777777")
                .email("u@emal.com").telefone("(77) 7 7777-7777")
                .ativo(true).perfis(perfis).build();
    }

    private Set<String> perfisGravados() {
        em.flush();
        em.clear();
        return usuarioRepository.findById(usuarioId).orElseThrow().getPerfis().stream()
                .map(Perfil::getNome).collect(java.util.stream.Collectors.toSet());
    }

    @Test
    @DisplayName("mantendo o mesmo perfil, salva os dados sem erro")
    void mesmoPerfil() {
        service.atualizar(usuarioId, edicao(Set.of("PACIENTE")));

        assertEquals(Set.of("PACIENTE"), perfisGravados());
        assertEquals("Usuario 3 editado",
                usuarioRepository.findById(usuarioId).orElseThrow().getNomeCompleto());
    }

    @Test
    @DisplayName("acrescentando um perfil, mantem o anterior")
    void acrescentaPerfil() {
        service.atualizar(usuarioId, edicao(Set.of("PACIENTE", "PROFISSIONAL")));

        assertEquals(Set.of("PACIENTE", "PROFISSIONAL"), perfisGravados());
    }

    @Test
    @DisplayName("trocando o perfil, remove o que saiu")
    void trocaPerfil() {
        service.atualizar(usuarioId, edicao(Set.of("PROFISSIONAL")));

        assertEquals(Set.of("PROFISSIONAL"), perfisGravados());
    }
}
