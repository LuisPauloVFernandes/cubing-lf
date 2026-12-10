# Cubing LF

Aplicação desktop para cubos mágicos (Java 21 + JavaFX 21, Maven), feita de raiz.
Parte do Cronómetro de Cubos, o projeto anterior.
**É só para cubos das modalidades WCA (e o FTO).**

## Secções

| Secção | Estado | O que tem |
|---|---|---|
| ⏱ Cronómetro | feito (vem do Cronómetro de Cubos) | 17 modalidades WCA + FTO, scrambles oficiais, inspeção com sons, sessões, estatísticas, histórico, treinos, reconstrução, Stackmat |
| ▦ Cubo 3D | feito | Os puzzles WCA (e o FTO) em 3D: escrever ou gerar movimentos, animar, inverter, velocidade |
| ⚙ Solver | por fazer | Cores à mão (depois pela câmara) e solução passo a passo |
| ✎ Aprender | por fazer | Tutoriais, manuais em PDF e vídeos do canal |

**Idioma:** português ou inglês (botões PT / EN no fundo do menu lateral; muda ao voltar a abrir). As traduções estão em `src/main/resources/pt/cubinglf/en.tsv` e o manual inglês em `manual_en.txt`.

## Dados

Ficam em `%USERPROFILE%\.cubing-lf`. Na primeira vez, a app copia os tempos e as
preferências do Cronómetro de Cubos (`.cronometro-cubos`); os originais não se alteram.

## Executar

```
mvn javafx:run
```

## Testes

```
mvn test
```

## Licença

MIT — ver [LICENSE](LICENSE). Desenvolvido por LPF · 2026.
