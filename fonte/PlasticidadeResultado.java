
/**
 * Encapsula todos os resultados de uma análise elastoplástica iterativa.
 * Imutável — construída uma única vez pela PlasticidadeCorretora.
 */
public class PlasticidadeResultado {

    // Campo completo de deslocamentos (3 × num_nós), incluindo prescritos
    private final double[] deslocamentosFinais;   

    // Histórico da norma do resíduo a cada iteração
    private final double[] residualNormHist;

    // Número de iterações realizadas
    private final int numIteracoes;

    // Convergiu? (true se ||R|| < tolerância antes de atingir maxIter)
    private final boolean convergiu;


    /**
     * Construtor completo.
     */
    public PlasticidadeResultado(
            double[] deslocamentosFinais,           
            double[] residualNormHist,
            int numIteracoes,
            boolean convergiu) {

        // Fazer cópias para imutabilidade e segurança
        this.deslocamentosFinais = deslocamentosFinais.clone();        
        
        // residualNormHist pode ter posições não preenchidas (se convergiu antes)
        int ultimo = numIteracoes + 1;
        this.residualNormHist = new double[ultimo];
        System.arraycopy(residualNormHist, 0, this.residualNormHist, 0, ultimo);
        
        this.numIteracoes = numIteracoes;
        this.convergiu = convergiu;
    }


    // ── GETTERS (apenas leitura) ──

    /**
     * Campo completo de deslocamentos finais (inclui DOFs livres e prescritos).
     * Ordem: [u_x1, u_y1, u_z1, u_x2, u_y2, u_z2, ...]
     */
    public double[] getDeslocamentosFinais() {        
        return deslocamentosFinais.clone(); // retorno copiado para imutabilidade
    }    

    /**
     * Histórico da norma do resíduo a cada iteração.
     * Pode ser usado para plotar a curva de convergência.
     */
    public double[] getResidualNormHist() {
        return residualNormHist.clone();
    }

    /**
     * Número de iterações realizadas (útil para verificar se atingiu maxIter).
     */
    public int getNumIteracoes() {
        return numIteracoes;
    }

    /**
     * O algoritmo convergiu antes de atingir o máximo de iterações?
     */
    public boolean isConvergiu() {
        return convergiu;
    }
}

