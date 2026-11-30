import java.util.*;

/**
 * Reduz um sistema linear Ax = b quando alguns DOFs têm valores prescritos.
 * Para cada DOF prescrito k com valor u_k:
 *   1. Remove a linha k e a coluna k do sistema
 *   2. Move o termo A[i][k]*u_k para o lado direito (b[i])
 * O resultado é um sistema menor para os DOFs livres.
 */
public class RedutorSistema {

    /**
     * Realiza a redução do sistema.
     *
     * @param A Matriz de coeficientes original [n][n]     
     * @param deslocamentosPrescritos Lista de DeslocamentoPrescrito (de Incremento)
     * @param totalDOFs Número total de DOFs do sistema original (n)
     * @return ResultadoReduzido contendo A' e b'
     */
    public static ResultadoReduzido reduzir(
            double[][] A,            
            List<DeslocamentoPrescrito> deslocamentosPrescritos,
            int totalDOFs) {

        int n = A.length;
        if (n != A[0].length  || n != totalDOFs)
            throw new IllegalArgumentException("Dimensões inconsistentes");

        // ── PASSO 1: Mapear quais DOFs estão prescritos ──
        boolean[] ePrescrito = new boolean[n];      // ePrescrito[i] = true se DOF i é prescrito
        double[] valorPrescrito = new double[n];    // valorPrescrito[i] = valor do DOF i

        // Preencher com false/0 inicialmente
        Arrays.fill(ePrescrito, false);
        Arrays.fill(valorPrescrito, 0.0);

        // Marcar os DOFs prescritos a partir da lista
        for (DeslocamentoPrescrito dp : deslocamentosPrescritos) {
            // Cada Ponto tem 3 DOFs (x, y, z)
            // O índice do Ponto na malha global
            int pontoIdx = dp.getP();
            boolean[] fixo = dp.getFixo();   // [x,y,z] → true se prescrito
            double[] desloc = dp.getDeslocamento(); // [u_x, u_y, u_z]

            // Para cada direção d ∈ {0,1,2}
            for (int d = 0; d < 3; d++) {
                if (fixo[d]) {
                    int dof = pontoIdx * 3 + d; // mapeamento global DOF
                    if (dof < n) {
                        ePrescrito[dof] = true;
                        valorPrescrito[dof] = desloc[d];
                        
                    }
                }
            }
        }

        // ── PASSO 2: Construir lista de DOFs livres e mapeamentos ──
        List<Integer> dofsLivres = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (!ePrescrito[i]) dofsLivres.add(i);
        }
        int m = dofsLivres.size(); // tamanho do sistema reduzido
        
        // Mapa: índice original → índice no sistema reduzido (ou -1 se prescrito)
        int[] idxReduzido = new int[n];
        Arrays.fill(idxReduzido, -1);
        for (int novoIdx = 0; novoIdx < m; novoIdx++) {
            int idxOriginal = dofsLivres.get(novoIdx);
            idxReduzido[idxOriginal] = novoIdx;
            
        }
        

        // ── PASSO 3: Construir A' e b' ──
        double[][] A_reduzido = new double[m][m];
        double[] b_reduzido = new double[m];

        // Para cada linha i do sistema original
        for (int i = 0; i < n; i++) {
            if (ePrescrito[i]) continue; // pular linhas prescritas

            int i_red = idxReduzido[i]; // nova linha em A'
            double b_i_novo = 0;

            // Para cada coluna j do sistema original
            for (int j = 0; j < n; j++) {
                if (ePrescrito[j]) {
                    // DOF j é prescrito → contribui para o lado direito
                    // b'[i] -= A[i][j] * u_j
                    b_i_novo -= A[i][j] * valorPrescrito[j];                    
                } else {
                    // DOF j é livre → entra em A'
                    int j_red = idxReduzido[j];
                    A_reduzido[i_red][j_red] = A[i][j];
                }
                
            }
            b_reduzido[i_red] = b_i_novo;
        }

        return new ResultadoReduzido(A_reduzido, b_reduzido, dofsLivres, ePrescrito, valorPrescrito);
    }
}
