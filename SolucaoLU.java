/**
 * Resolve sistemas lineares Ax = b via decomposição LU com pivoteamento parcial.
 * Mais eficiente que eliminação de Gauss quando se resolve múltiplos sistemas
 * com a mesma matriz A e diferentes vetores b.
 */
public class SolucaoLU {

    private final int n;
    private final double[][] LU;      // Armazena L (triangular inferior, sem 1s na diagonal) + U (triangular superior)
    private final int[] permutacao;   // Permutação das linhas (pivoteamento)
    private boolean fatorada = false;

    /**
     * Construtor: recebe a matriz A e fatora em LU imediatamente.
     */
    public SolucaoLU(double[][] matrizA) {
        n = matrizA.length;
        if (matrizA[0].length != n) throw new IllegalArgumentException("Matriz deve ser quadrada");

        // Copiar A para não modificar original
        LU = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                LU[i][j] = matrizA[i][j];

        permutacao = new int[n];
        for (int i = 0; i < n; i++) permutacao[i] = i;

        fatorarLU();
        fatorada = true;
    }

    /**
     * Fatoração LU com pivoteamento parcial (Doolittle com troca de linhas).
     * Armazena L e U na mesma matriz LU:
     *   - U é a parte triangular superior (incluindo diagonal)
     *   - L é a parte triangular inferior (diagonal de L = 1 implícita)
     */
    private void fatorarLU() {
        for (int k = 0; k < n; k++) {
            // ── PIVOTAMENTO PARCIAL ──
            int pivoRow = k;
            double maxVal = Math.abs(LU[k][k]);
            for (int i = k + 1; i < n; i++) {
                double absVal = Math.abs(LU[i][k]);
                if (absVal > maxVal) {
                    maxVal = absVal;
                    pivoRow = i;
                }
            }

            if (maxVal < 1e-16) {
                throw new RuntimeException("Matriz singular ou quase singular (det ≈ 0)");
            }

            // Trocar linhas k e pivoRow, se necessário
            if (pivoRow != k) {
                trocarLinhas(LU, k, pivoRow);
                int temp = permutacao[k];
                permutacao[k] = permutacao[pivoRow];
                permutacao[pivoRow] = temp;
            }

            // ── ELIMINAÇÃO ──
            for (int i = k + 1; i < n; i++) {
                double fator = LU[i][k] / LU[k][k];
                LU[i][k] = fator; // Armazena L[i][k] (L tem 1s implícitos na diagonal)

                for (int j = k + 1; j < n; j++) {
                    LU[i][j] -= fator * LU[k][j];
                }
            }
        }
        // Após a fatoração:
        //   LU[i][j] para i<=j  → U[i][j]
        //   LU[i][j] para i>j    → L[i][j] (com L[i][i]=1 implícito)
    }

    private static void trocarLinhas(double[][] M, int i, int j) {
        if (i == j) return;
        double[] temp = M[i];
        M[i] = M[j];
        M[j] = temp;
    }

    /**
     * Resolve o sistema Ax = b para um vetor b dado.
     * Aplica a mesma permutação de linhas em b.
     */
    public double[] resolver(double[] b) {
        if (!fatorada) throw new IllegalStateException("Matriz não fatorada");
        if (b.length != n) throw new IllegalArgumentException("Vetor b tem tamanho incorreto");

        // Aplicar permutação em b
        double[] bp = new double[n];
        for (int i = 0; i < n; i++)
            bp[i] = b[permutacao[i]];

        // ── 1. Resolver Ly = bp (substituição progressiva) ──
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            for (int j = 0; j < i; j++) {
                sum += LU[i][j] * y[j]; // LU[i][j] = L[i][j] para i>j
            }
            y[i] = bp[i] - sum; // L[i][i]=1 implícito
        }

        // ── 2. Resolver Ux = y (substituição regressiva) ──
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = 0.0;
            for (int j = i + 1; j < n; j++) {
                sum += LU[i][j] * x[j]; // LU[i][j] = U[i][j] para i<=j
            }
            x[i] = (y[i] - sum) / LU[i][i];
        }
        return x;
    }

    /**
     * Calcula o determinante de A a partir da fatoração LU.
     * O(n) após a fatoração.
     */
    public double determinante() {
        double det = 1.0;
        int sinal = 1;
        for (int i = 0; i < n; i++) {
            if (i != permutacao[i]) sinal *= -1;
            det *= LU[i][i];
        }
        return sinal * det;
    }
}
