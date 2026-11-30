import java.util.*;

public class SistemaDeEquacoes{

/**
 * Monta a matriz de rigidez global a partir da conectividade e das matrizes dos elementos.
 *
 * @param numNos Total de nós na malha
 * @param conectividade conn[e][a] = id global do nó do vértice a do elemento e
 * @param elementos Lista de Elemento, um por elemento, na mesma ordem da conectividade
 * @return Matriz de rigidez global K_global[3*numNos][3*numNos]
 */
public static double[][] montarKGlobal(
        int numNos,
        int[][] conectividade,
        Elemento[] elementos) {

    int NDOF = 3 * numNos;
    double[][] K = new double[NDOF][NDOF];

    // ── LOOP SOBRE TODOS OS ELEMENTOS ──
    for (int e = 0; e < conectividade.length; e++) {

        // 1. Obter matriz de rigidez do elemento e        
        double[][] K_e = elementos[e].calcularMatrizRigidez();
        //double[][] K_e = elementos[e].calcularMatrizRigidezCentro();

        // 2. Obter os 8 nós globais deste elemento
        int[] nosDoElemento = conectividade[e]; // [a=0..7] → nodeID

        // 3. Vetor de mapeamento: local DOF → global DOF
        int[] dofMap = new int[24]; // 8 nós × 3 direções
        for (int a = 0; a < 8; a++) {
            int nodeID = nosDoElemento[a];
            dofMap[3*a + 0] = 3*nodeID + 0; // x
            dofMap[3*a + 1] = 3*nodeID + 1; // y
            dofMap[3*a + 2] = 3*nodeID + 2; // z
            
        }

        // 4. Assembléia: K_global[i][j] += K_e[I][J]
        for (int I = 0; I < 24; I++) {
            int i_global = dofMap[I];
            for (int J = 0; J < 24; J++) {
                int j_global = dofMap[J];
                K[i_global][j_global] += K_e[I][J];
                
            }
        }
    }   
    
    return K;
}

}
