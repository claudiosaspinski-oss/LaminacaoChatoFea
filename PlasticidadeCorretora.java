 
 
import java.util.*;
import java.util.function.Supplier;

/**
 * Corrige iterativamente um campo de deslocamentos elástico para levar em conta
 * escoamento plástico (von Mises, sem encruamento), mantendo a matriz de rigidez
 * elástica fixa.
 */
public class PlasticidadeCorretora {

    // --- CAMADAS DE ENTRADA ---
    private final Barra barra;
    private final int[][] conectividade;
    private final Elemento[] elementos;
    private final double[] deslocInicial;        // campo de deslocamentos elástico completo (3 × num_nós)
    private final double[][] K_reduzido;         // matriz de rigidez reduzida (DOFs livres)    
    private final List<DeslocamentoPrescrito> prescritos;
    private double[][][] sigmaCorr;
    
    // --- MATERIAL ---
    private final double lambda, mu, sigma_y;
    
    // --- CONTROLE DA ITERAÇÃO ---
    private final int maxIter;
    private final double tolerancia;
    private double[] deltaU;

    // --- SAÍDA INTERNA ---
    private PlasticidadeResultado resultadoFinal;

    /**
     * Construtor completo.
     * 
     * @param barra Classe Barra com malha e propriedades estáticas
     * @param conectividade Matriz [ne][8] da Barra
     * @param elementos Array de Elemento (um por elemento, na mesma ordem da conectividade)
     * @param deslocInicial Campo de deslocamentos elástico inicial (tamanho 3 × num_nós)
     * @param K_reduzido Matriz de rigidez reduzida (apenas DOFs livres)
     * @param prescritos Lista de DeslocamentoPrescrito (da classe CondicoesDeContorno)
     * @param tolerancia Tolerância para convergência do resíduo (ex: 1e-6)
     * @param maxIter Máximo de iterações (ex: 50)
     */
    public PlasticidadeCorretora(
            Barra barra,
            int[][] conectividade,
            Elemento[] elementos,
            double[] deslocInicial,
            double[][] K_reduzido,            
            List<DeslocamentoPrescrito> prescritos,
            double[][][] sigma,
            double tolerancia,
            int maxIter) {

        this.barra = barra;
        this.conectividade = conectividade;
        this.elementos = elementos;
        this.deslocInicial = deslocInicial.clone();
        this.K_reduzido = K_reduzido; // assume-se já copiada       
        this.prescritos = prescritos; 
        this.sigmaCorr = new double[elementos.length][8][6];
        for (int e = 0;e<elementos.length;e++){
          for (int g=0;g<8;g++){
            for (int s=0;s<6;s++){
              sigmaCorr[e][g][s] = sigma[e][g][s];
            }
          }
        }
        
        this.lambda = barra.getLambda();
        this.mu = barra.getMu();
        this.sigma_y = barra.getEscoamento();        
        this.tolerancia = tolerancia;
        this.maxIter = maxIter;
    }
    
   

    /**
     * Executa o algoritmo iterativo de correção plástica.
     * 
     * @return Resultado contendo deslocamentos finais, tensões von Mises por elemento,
     *         e estatísticas da convergência
     */
    public PlasticidadeResultado resolver() {
        int numNos = barra.getPontos().size();
        int numDOFs = 3 * numNos;
        int numLivres = K_reduzido.length;  // tamanho da matriz reduzida

        // ── Mapeamento DOF livre ↔ DOF global ──
        boolean[] eFixo = new boolean[numDOFs];
        double[] u_prescrito = new double[numDOFs];
        
        // Preencher DOFs prescritos (fixos)
        for (DeslocamentoPrescrito dp : prescritos) {
            int idxPonto = dp.getP();
            boolean[] fixo = dp.getFixo();    // [false, true, false] por exemplo
            double[] desloc = dp.getDeslocamento(); // [?, 1.0, ?]
            
            for (int d = 0; d < 3; d++) {
                if (fixo[d]) {
                    int dof = 3 * idxPonto + d;
                    eFixo[dof] = true;
                    u_prescrito[dof] = desloc[d];
                }
            }
        }
        
        // Construir mapa: DOF livre global → índice na matriz reduzida
        int[] idxLivreParaReduzido = new int[numDOFs];
        Arrays.fill(idxLivreParaReduzido, -1);
        int cont = 0;
        for (int i = 0; i < numDOFs; i++) {
            if (!eFixo[i]) {
                idxLivreParaReduzido[i] = cont++;
            }
        }

        // ── INICIALIZAÇÃO DO LOOP ──
        double[] u_atual = deslocInicial.clone();  // campo completo (livres + prescritos)
        deltaU = u_atual.clone();
        double[] f_elem = new double[24];
        double[] fInt = new double[numLivres];
        double[] vonMisesAnterior = null;
        double[] residualNormHist = new double[maxIter + 1];
        SolucaoLU solver = new SolucaoLU(K_reduzido);        
        double[] residuo = new double[numLivres];
        double[][] sigma_trial = new double[8][6];        
        boolean[][] plastico = new boolean[elementos.length][8];        
        double[] desloc_elem = new double[24];
        
        
        int iter;      
        
        for (iter = 0; iter <= maxIter; iter++) {
            // ── PASSO 1: Calcular tensões trial elásticas em todos os elementos ──          
            
            for (int e = 0; e < elementos.length; e++) { 
               
            
            // Montar deslocamentos locais do elemento e
                
                for (int j = 0; j < 8; j++) {
                    int no_global = conectividade[e][j];
                    int base = 3 * no_global;
                    desloc_elem[3 * j]     = deltaU[base];
                    desloc_elem[3 * j + 1] = deltaU[base + 1];
                    desloc_elem[3 * j + 2] = deltaU[base + 2];
                    
                }                
                  
                
                // Calcular deformação e tensão trial elástica
                double[][] epsilon = elementos[e].calcularDeformacao(desloc_elem);
                double[][] stress  = elementos[e].calcularTensao(epsilon); // D_elástico · ε
                double vm = 0.0;
                
                  for (int Gauss = 0;Gauss<8;Gauss++){
                    for (int i=0;i<6;i++){                      
                      sigma_trial[Gauss][i] = stress[Gauss][i] + sigmaCorr[e][Gauss][i];                      
                    }              
                
                    // Calcular von Mises                                 
                    vm = vonMisesStress(sigma_trial[Gauss]);
                    
                
                    // Verificar escoamento
                    if (vm > sigma_y) {
                       plastico[e][Gauss] = true;
                        // Aplicar retorno radial von Mises (sem encruamento)
                       sigmaCorr[e][Gauss] = radialReturn(sigma_trial[Gauss], vm, sigma_y);
                    } else {
                    plastico[e][Gauss] = false;                    
                      sigmaCorr[e][Gauss] = sigma_trial[Gauss].clone();
                    }                    
                  }              
            
            
            // ── PASSO 2: Calcular resíduo de forças internas ──
            
                           
                // Montar força nodal do elemento a partir de σ
                // f_node = B^T · σ · dV  (integração nos pontos de Gauss)                
                f_elem = elementos[e].forcaNodalDeStress(sigmaCorr[e]);       
                
                
                // Distribuir para o vetor residual global reduzido               
                
                for (int j = 0; j < 8; j++) {
                    int no_global = conectividade[e][j];
                    for (int d = 0; d < 3; d++) {
                        int dof = 3 * no_global + d;
                        if (!eFixo[dof]) {                           
                            int idxRed = idxLivreParaReduzido[dof]; 
                            fInt[idxRed] += f_elem[3 * j + d];
                        }                     
                    }
                }                
                
             }            
            
            
            // ── PASSO 3: Checar convergência ──
            for (int i=0;i<fInt.length;i++){
                residuo[i] = - fInt[i];               
            }
            
            double normR = normaRobusta(residuo);            
            residualNormHist[iter] = normR;
            
            // Critério: resíduo relativo < tolerância
            if (iter > 0 && normR < tolerancia) {
                // Convergiu!
                break;
            }
            
            // ── PASSO 4: Resolver para correção Δu nos DOFs livres ──
            if (iter == maxIter) {
                // Não convergiu, mas retornamos o melhor resultado obtido
                break;
            }
            
            // Resolver K' · Δu'_livre = R_livre
            // (K_reduzido é constante — reutilizamos o fatoramento LU a cada iteração)
            
            double[] delta_u_livre = solver.resolver(residuo);  
            
            
            for (int i=0;i<fInt.length;i++){
                    fInt[i] = 0;                    
            }          
            
            
            // Atualizar u_atual (apenas DOFs livres)
            for (int dof = 0; dof < numDOFs; dof++) {
                if (!eFixo[dof]) {
                    int idxRed = idxLivreParaReduzido[dof];
                    u_atual[dof] += delta_u_livre[idxRed];
                    deltaU[dof] = delta_u_livre[idxRed];
                    
                }
            }
            
            // Preservar DOFs prescritos (eles NÃO se alteram na iteração)
            for (int dof = 0; dof < numDOFs; dof++) {
                if (eFixo[dof]) {
                    u_atual[dof] = u_prescrito[dof];
                    deltaU[dof] = 0;                    
                }
            }
        }
        /*
        // ── PÓS-PROCESSAMENTO: Calcular tensões finais corrigidas no centro dos elementos──
        double[] vonMisesFinal = new double[elementos.length];
        double[][] tensaoFinal = new double[elementos.length][6];
        
        for (int e = 0; e < elementos.length; e++) {
            for (int j = 0; j < 8; j++) {
                int no_global = conectividade[e][j];
                int base = 3 * no_global;
                desloc_elem[3 * j]     = deltaU[base];
                desloc_elem[3 * j + 1] = deltaU[base + 1];
                desloc_elem[3 * j + 2] = deltaU[base + 2];
            }
            double[] epsilonCentro = elementos[e].calcularDeformacaoCentro(desloc_elem);
            double[] sigmaCentro = elementos[e].calcularTensaoCentro(epsilonCentro);
            //double[] sigmaCentro = elementos[e].calcularTensaoDireta(desloc_elem);            
            
            // O sigma pode estar fora da superfície de escoamento por arredondamento numérico
            // Forçamos o retorno final para garantir σ_vM ≤ σ_y
            double vm = vonMisesStress(sigmaCentro);
            if (vm > sigma_y) {
                sigmaCentro = radialReturn(sigmaCentro, vm, sigma_y);
            }
            vonMisesFinal[e] = vonMisesStress(sigmaCentro);
            tensaoFinal[e] = sigmaCentro;
        }
        */
        // Construir resultado
        resultadoFinal = new PlasticidadeResultado(
            u_atual,            
            residualNormHist,
            iter,
            (iter <= maxIter && residualNormHist[iter] < tolerancia)
        );
        
        return resultadoFinal;
    }

    // ──────────────────────────────────────────────────────
    //  MÉTODOS AUXILIARES (estáticos ou privados)
    // ──────────────────────────────────────────────────────
    
    
    //calcula de forma robusta a norma de um vetor:
    
    private static double normaRobusta(double[] R) {
      double scale = 0.0;
      double sum = 1.0;
    
      // Primeiro passo: encontrar o maior valor em magnitude
      for (double x : R) {
         double absx = Math.abs(x);
          if (absx > scale) {
            sum = 1.0 + sum * Math.pow(scale / absx, 2);
            scale = absx;
          }
          else if (absx > 0){
            sum += Math.pow(absx / scale, 2);
          }
          else continue;
      }
      return scale * Math.sqrt(sum);
    }
    
    
    /**
     * Calcula a tensão von Mises equivalente a partir do tensor de tensões (6 componentes).
     * σ_vM = sqrt(3/2 s:s) onde s é o deviatório.
     */
    private static double vonMisesStress(double[] sigma) {
        // sigma = {σ_xx, σ_yy, σ_zz, σ_xy, σ_yz, σ_zx}
        double s11 = sigma[0] - (sigma[0] + sigma[1] + sigma[2]) / 3.0;
        double s22 = sigma[1] - (sigma[0] + sigma[1] + sigma[2]) / 3.0;
        double s33 = sigma[2] - (sigma[0] + sigma[1] + sigma[2]) / 3.0;
        double s12 = sigma[3];
        double s23 = sigma[4];
        double s31 = sigma[5];
        
        double J2 = 0.5 * (
              s11 * s11 + s22 * s22 + s33 * s33
            + 2 * (s12 * s12 + s23 * s23 + s31 * s31)
        );
        return Math.sqrt(3.0 * J2);
    }
 
 /**
     * Retorna radialmente a tensão trial para a superfície de von Mises.
     * Sem encruamento: projeta exatamente sobre a superfície original.
     */
    private static double[] radialReturn(double[] sigma_trial, double vm_trial, double sigma_y) {
        // Se já está dentro, não precisa corrigir
        if (vm_trial <= sigma_y) return sigma_trial.clone();

        // Deviator do trial: s_trial = sigma_trial - (1/3)tr(sigma)·I
        double p = (sigma_trial[0] + sigma_trial[1] + sigma_trial[2]) / 3.0;
        double[] s_trial = new double[6];
        s_trial[0] = sigma_trial[0] - p;
        s_trial[1] = sigma_trial[1] - p;
        s_trial[2] = sigma_trial[2] - p;
        s_trial[3] = sigma_trial[3];
        s_trial[4] = sigma_trial[4];
        s_trial[5] = sigma_trial[5];

        // Norma do deviator: ||s|| = sqrt(2·J2) = (2/√3)·σ_vM_trial
        // Mas calculamos diretamente:
        double norm_s = Math.sqrt(
              s_trial[0]*s_trial[0] + s_trial[1]*s_trial[1] + s_trial[2]*s_trial[2]
            + 2*(s_trial[3]*s_trial[3] + s_trial[4]*s_trial[4] + s_trial[5]*s_trial[5])
        );

        // Se norm_s ≈ 0 (hidrostático puro), não há direção de desvio para retornar
        if (norm_s < 1e-15) {
            // Retorna tensão hidrostática com qualquer σ_vM = σ_y
            // (na prática, qualquer direção de desvio serve — escolhemos arbitrariamente)
            double[] sigma_corr = sigma_trial.clone();
            sigma_corr[0] = p + sigma_y / Math.sqrt(3.0);
            sigma_corr[1] = p + sigma_y / Math.sqrt(3.0);
            sigma_corr[2] = p - 2.0 * sigma_y / Math.sqrt(3.0); // mantém traço p·3
            sigma_corr[3] = 0; sigma_corr[4] = 0; sigma_corr[5] = 0;
            return sigma_corr;
        }

        // Fator de escala para projetar sobre a superfície:
        // s_corr = s_trial · (σ_y / σ_vM_trial)
        double escala = sigma_y / vm_trial;  // vm_trial > σ_y garantido pelo if acima

        double[] s_corr = new double[6];
        for (int i = 0; i < 6; i++) {
            s_corr[i] = s_trial[i] * escala;
        }

        // Reconstruir tensão corrigida: σ_corr = s_corr + p·I
        double[] sigma_corr = new double[6];
        sigma_corr[0] = s_corr[0] + p;
        sigma_corr[1] = s_corr[1] + p;
        sigma_corr[2] = s_corr[2] + p;
        sigma_corr[3] = s_corr[3];
        sigma_corr[4] = s_corr[4];
        sigma_corr[5] = s_corr[5];

        return sigma_corr;
    }   
    
    public double[][][] getSigmaFinalDaInteracao(){
    
    return sigmaCorr;
    
    }
    
    public double getVonMises(double[] sigmaCorr){
      double vm = vonMisesStress(sigmaCorr);
      
      return vm;
    }
    
    public double[] getDeltaU(){
    
    return deltaU;
    
    }
   
}

