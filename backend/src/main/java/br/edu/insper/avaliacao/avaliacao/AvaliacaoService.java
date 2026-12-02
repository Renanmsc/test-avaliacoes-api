package br.edu.insper.avaliacao.avaliacao;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import java.util.List;

@Service
@Validated
@Transactional(readOnly = true)
public class AvaliacaoService {
    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public List<Avaliacao> listarTodas() {
        return avaliacaoRepository.findAll(Sort.by(Sort.Direction.DESC, "data", "id"));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public Avaliacao criar(@NotNull @Valid Avaliacao avaliacao) {
        // Esta rota sempre cadastra; um ID recebido não pode atualizar outra avaliação.
        avaliacao.setId(null);
        avaliacao.setProfessor(avaliacao.getProfessor().strip());
        avaliacao.setMateria(avaliacao.getMateria().strip());
        avaliacao.setAluno(avaliacao.getAluno().strip());
        return avaliacaoRepository.save(avaliacao);
    }
}
