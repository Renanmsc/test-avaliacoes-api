package br.edu.insper.avaliacao.avaliacao;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Check;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Getter
@Setter
@Table(name = "avaliacoes")
@Check(constraints = "nota >= 0 AND nota <= 10")
public class Avaliacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o professor.")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String professor;

    @NotBlank(message = "Informe a matéria.")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String materia;

    @NotNull(message = "Informe a data.")
    @Column(nullable = false)
    private LocalDate data;

    @NotNull(message = "Informe a nota.")
    @DecimalMin(value = "0", message = "A nota deve ser de 0 a 10.")
    @DecimalMax(value = "10", message = "A nota deve ser de 0 a 10.")
    @Digits(integer = 2, fraction = 2, message = "Use até duas casas decimais.")
    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal nota;

    @NotBlank(message = "Informe o aluno.")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String aluno;
}
