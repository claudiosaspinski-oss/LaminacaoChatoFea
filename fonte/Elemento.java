import java.util.*;

/**
 * Elemento finito hexaédrico de 8 nós.
 * Calcula Jacobiano, inversa, matriz de rigidez K via Gauss (8 pontos),
 * deformações epsilon, tensões sigma e forças internas.
 */
public class Elemento {

    // Coordenadas de referência dos 8 vértices do cubo [-1,1]^3
    private static final double[] xRef = {-1, +1, +1, -1, -1, +1, +1, -1};
    private static final double[] yRef = {-1, -1, +1, +1, -1, -1, +1, +1};
    private static final double[] zRef = {-1, -1, -1, -1, +1, +1, +1, +1};

    private final No[] nos; // 8 vértices com coordenadas reais e deslocamentos

    // Constantes de Lamé (em MPa)
    private static final double LAMBDA = Barra.getLambda();
    private static final double MU     = Barra.getMu();    
    
    public Elemento(No[] nos) {
        if (nos.length != 8)
            throw new IllegalArgumentException("Elemento requer 8 nós");
        this.nos = nos.clone();
    } 
    

    // --- FUNÇÕES DE FORMA N_a(ξ,η,ζ) ---
    public static double ff(int a, double xi, double eta, double zeta) {
        // N_a = 1/8 * (1 + ξ_a*ξ) * (1 + η_a*eta) * (1 + ζ_a*zeta)
        double sx = (xRef[a] > 0) ? +1 : -1;
        double sy = (yRef[a] > 0) ? +1 : -1;
        double sz = (zRef[a] > 0) ? +1 : -1;
        return 0.125 * (1 + sx * xi) * (1 + sy * eta) * (1 + sz * zeta);
    }

    // --- DERIVADAS dN/dXi, dN/dEta, dN/dZeta ---
    public static double dN_dXi(int a, double xi, double eta, double zeta) {
        double sx = (xRef[a] > 0) ? +1 : -1;
        double sy = (yRef[a] > 0) ? +1 : -1;
        double sz = (zRef[a] > 0) ? +1 : -1;
        // Derivada em ξ: apenas o primeiro termo é derivado
        return 0.125 * sx *
            (1 + sy * eta) *
            (1 + sz * zeta);
    }

    public static double dN_dEta(int a, double xi, double eta, double zeta) {
        double sx = (xRef[a] > 0) ? +1 : -1;
        double sy = (yRef[a] > 0) ? +1 : -1;
        double sz = (zRef[a] > 0) ? +1 : -1;
        // Derivada em η: apenas o segundo termo é derivado
        return 0.125 * sy *
            (1 + sx * xi) *
            (1 + sz * zeta);
    }

    public static double dN_dZeta(int a, double xi, double eta, double zeta) {
        double sx = (xRef[a] > 0) ? +1 : -1;
        double sy = (yRef[a] > 0) ? +1 : -1;
        double sz = (zRef[a] > 0) ? +1 : -1;
        // Derivada em ζ: apenas o terceiro termo é derivado
        return 0.125 * sz *
            (1 + sx * xi) *
            (1 + sy * eta);
    }

    // --- MATRIZ JACOBIANA J e sua inversa ---
    public static class JacobianoResult {
        public final double[][] J;      // 3x3
        public final double[][] J_inv;  // 3x3
        public final double det;

        public JacobianoResult(double[][] J, double[][] J_inv, double det) {
            this.J = J; this.J_inv = J_inv; this.det = det;
        }
    }

    /**
     * Calcula a matriz Jacobiana J no ponto (xi,eta,zeta) do cubo de referência.
     * @param xi, eta, zeta coordenadas de referência
     * @return objeto com J, J_inv e detJ
     */
    public JacobianoResult calcularJacobiano(double xi, double eta, double zeta) {
        // Montar matriz X[8][3] com coordenadas reais dos 8 nós
        double[][] X = new double[8][3];
        for (int a=0; a<8; a++) {
            Vetor3D c = nos[a].coordenada;
            X[a][0] = c.x; X[a][1] = c.y; X[a][2] = c.z;
        }        

        // Calcular dN/dXi, dN/dEta, dN/dZeta no ponto
        double[] dN_dXi = new double[8];
        double[] dN_dEta = new double[8];
        double[] dN_dZeta = new double[8];
        for (int a=0; a<8; a++) {
            dN_dXi[a] = dN_dXi(a, xi, eta, zeta);
            dN_dEta[a] = dN_dEta(a, xi, eta, zeta);
            dN_dZeta[a] = dN_dZeta(a, xi, eta, zeta);
        }

        // Montar J = [ ∂x/∂ξ  ∂y/∂ξ  ∂z/∂ξ ]
        //            [ ∂x/∂η  ∂y/∂η  ∂z/∂η ]
        //            [ ∂x/∂ζ  ∂y/∂ζ  ∂z/∂ζ ]
        double[][] J = new double[3][3];
        for (int i=0; i<3; i++) for (int j=0; j<3; j++) J[i][j] = 0.0;

        for (int a=0; a<8; a++) {
            J[0][0] += dN_dXi[a] * X[a][0]; // ∂x/∂ξ
            J[0][1] += dN_dXi[a] * X[a][1]; // ∂y/∂ξ
            J[0][2] += dN_dXi[a] * X[a][2]; // ∂z/∂ξ

            J[1][0] += dN_dEta[a] * X[a][0]; // ∂x/∂η
            J[1][1] += dN_dEta[a] * X[a][1]; // ∂y/∂η
            J[1][2] += dN_dEta[a] * X[a][2]; // ∂z/∂η

            J[2][0] += dN_dZeta[a] * X[a][0]; // ∂x/∂ζ
            J[2][1] += dN_dZeta[a] * X[a][1]; // ∂y/∂ζ
            J[2][2] += dN_dZeta[a] * X[a][2]; // ∂z/∂ζ
        }

        // Inverter J e calcular determinante
        double[][] J_inv = new double[3][3];
        double det = calcularDet3x3(J);
        if (Math.abs(det) > 1e-16) {
            calcularInv3x3(J, J_inv);
        } else {
            for (int i=0; i<3; i++) java.util.Arrays.fill(J_inv[i], 0.0);
        }
        return new JacobianoResult(J, J_inv, det);
    }

    // Determinante de matriz 3x3
    private static double calcularDet3x3(double[][] A) {
        return A[0][0]*(A[1][1]*A[2][2] - A[1][2]*A[2][1])
             - A[0][1]*(A[1][0]*A[2][2] - A[1][2]*A[2][0])
             + A[0][2]*(A[1][0]*A[2][1] - A[1][1]*A[2][0]);
    }

    // Inversa de matriz 3x3 (preenche J_inv)
    private static void calcularInv3x3(double[][] A, double[][] A_inv) {
        double det = calcularDet3x3(A);
        if (Math.abs(det) < 1e-16) return;
        double invDet = 1.0 / det;
        A_inv[0][0] = (A[1][1]*A[2][2] - A[1][2]*A[2][1]) * invDet;
        A_inv[0][1] = (A[0][2]*A[2][1] - A[0][1]*A[2][2]) * invDet;
        A_inv[0][2] = (A[0][1]*A[1][2] - A[0][2]*A[1][1]) * invDet;
        A_inv[1][0] = (A[1][2]*A[2][0] - A[1][0]*A[2][2]) * invDet;
        A_inv[1][1] = (A[0][0]*A[2][2] - A[0][2]*A[2][0]) * invDet;
        A_inv[1][2] = (A[0][2]*A[1][0] - A[0][0]*A[1][2]) * invDet;
        A_inv[2][0] = (A[1][0]*A[2][1] - A[1][1]*A[2][0]) * invDet;
        A_inv[2][1] = (A[0][1]*A[2][0] - A[0][0]*A[2][1]) * invDet;
        A_inv[2][2] = (A[0][0]*A[1][1] - A[0][1]*A[1][0]) * invDet;
    }

    // --- DERIVADAS dN/dX, dN/dY, dN/dZ no ponto ---
    public double[][] calculardN_dXYZ(double xi, double eta, double zeta) {
        JacobianoResult jr = calcularJacobiano(xi, eta, zeta);
        double[][] J_inv = jr.J_inv;

        double[][] dN_dXi_eta_zeta = new double[8][3];
        for (int a=0; a<8; a++) {
            dN_dXi_eta_zeta[a][0] = dN_dXi(a, xi, eta, zeta);
            dN_dXi_eta_zeta[a][1] = dN_dEta(a, xi, eta, zeta);
            dN_dXi_eta_zeta[a][2] = dN_dZeta(a, xi, eta, zeta);
        }

        // dN/dX = dN/dXi * J_inv
        double[][] dN_dX = new double[8][3];
        for (int a=0; a<8; a++) {
            for (int j=0; j<3; j++) {
                dN_dX[a][j] = dN_dXi_eta_zeta[a][0] * J_inv[0][j]
                             + dN_dXi_eta_zeta[a][1] * J_inv[1][j]
                             + dN_dXi_eta_zeta[a][2] * J_inv[2][j];
            }
        }
        return dN_dX;
    }

    
    
    // --- MATRIZ DE RIGIDEZ (sem multiplicar matrizes) K via INTEGRAÇÃO DE GAUSS (8 pontos) ---
    public double[][] calcularMatrizRigidez() {
        // Pontos de Gauss 2x2x2 no cubo [-1,1]^3
        double[] gauss = { -Math.sqrt(1.0/3.0), +Math.sqrt(1.0/3.0) };
        double w = 1.0; // peso igual para todos os 8 pontos        
        double[][] K = new double[24][24];

        for (int ig=0; ig<2; ig++) {
            for (int jg=0; jg<2; jg++) {
                for (int kg=0; kg<2; kg++) {
                    double xi   = gauss[ig];
                    double eta  = gauss[jg];
                    double zeta = gauss[kg];

                    JacobianoResult jr = calcularJacobiano(xi, eta, zeta);
                    double detJ = jr.det;
                    double dV = detJ*w;
                    if (Math.abs(detJ) < 1e-16) continue;
                    
                    double[][] DN = calculardN_dXYZ(xi, eta, zeta);
                                                         
                    double l2mu = LAMBDA + 2.0*MU;                   
                   for (int i = 0; i < 8; i++) { 
                      // dNi/dx, dNi/dy, dNi/dz
                      double dix = DN[i][0];
                      double diy = DN[i][1];
                      double diz = DN[i][2];
                      for (int j = 0; j <8; j++) { 
                          // dNj/dx, dNj/dy, dNj/dz
                          double djx = DN[j][0];
                          double djy = DN[j][1];
                          double djz = DN[j][2];
                          
                          K[i*3 ][j*3 ] += (l2mu*dix*djx+ MU*(diy*djy + diz*djz))*dV;
                          K[i*3 ][j*3+1] += (LAMBDA*dix*djy+ MU*diy*djx)*dV;
                          K[i*3 ][j*3+2] += (LAMBDA*dix*djz+ MU*diz*djx)*dV;
                          
                          
                          K[i*3+1][j*3 ]+= (LAMBDA*diy*djx + MU*dix*djy)*dV;                           
                          K[i*3+1][j*3+1] += (l2mu*diy*djy+ MU*(diz*djz + dix*djx))*dV;
                          K[i*3+1][j*3+2] += (LAMBDA*diy*djz+ MU*diz*djy)*dV;
                          
                         
                          K[i*3+2][j*3 ]+= (LAMBDA*diz*djx + MU*dix*djz)*dV;
                          K[i*3+2][j*3+1]+= (LAMBDA*diz*djy + MU*diy*djz)*dV;                         
                          K[i*3+2][j*3+2] += (l2mu*diz*djz+ MU*(dix*djx + diy*djy))*dV;
                       }
                    }
                }
              }
            }            
        
        return K;
    } 
    
    
    // --- CÁLCULO DE DEFORMAÇÃO epsilon nos pontos de Gauss a partir dos deslocamentos ---
    public double[][] calcularDeformacao(double[] deslocamentos) {
        
        // Coordenadas de Gauss para ordem 2: ± 1/sqrt(3)
        double g = 1.0 / Math.sqrt(3.0);
        double[] gaussCoords = {-g, g};
        double[][] epsilon = new double[8][6]; // {ε_xx, ε_yy, ε_zz, γ_xy, γ_xz, γ_yz} em cada um dos 8 pontos de Gauss
        
        int Gauss = 0;
        
        // ── LOOP PELOS 8 PONTOS DE GAUSS (2 x 2 x 2) ──
        for (int i = 0; i < 2; i++) {
          double xi = gaussCoords[i];
        
            for (int j = 0; j < 2; j++) {
              double eta = gaussCoords[j];
            
                for (int k = 0; k < 2; k++) {
                  double zeta = gaussCoords[k];
                  
                    double[][] dN_dX = calculardN_dXYZ(xi, eta, zeta);                    
        
                    for (int a=0; a<8; a++) {
                      int base = 3*a;
                      double u_a = deslocamentos[base+0];
                      double v_a = deslocamentos[base+1];
                      double w_a = deslocamentos[base+2];

                      double dNdx = dN_dX[a][0];
                      double dNdy = dN_dX[a][1];
                      double dNdz = dN_dX[a][2];

                      epsilon[Gauss][0] += dNdx * u_a; // ε_xx = Σ ∂N_a/∂x · u_a
                      epsilon[Gauss][1] += dNdy * v_a; // ε_yy
                      epsilon[Gauss][2] += dNdz * w_a; // ε_zz
                      epsilon[Gauss][3] += 0.5*(dNdy * u_a + dNdx * v_a); // γ_xy
                      epsilon[Gauss][4] += 0.5*(dNdz * u_a + dNdx * w_a); // γ_xz
                      epsilon[Gauss][5] += 0.5*(dNdz * v_a + dNdy * w_a); // γ_yz
                    }                                
        
        Gauss += 1;
        
        
                  }
                }
              }
        return epsilon;
    }

    // --- CÁLCULO DE TENSÃO sigma a partir de epsilon em cada um dos 8 pontos de Gauss---
    public double[][] calcularTensao(double[][] epsilon) {
        double[][] sigma = new double[8][6];
        
        // σ_xx = λ(ε_xx+ε_yy+ε_zz) + 2μ ε_xx
        
        for(int i=0;i<8;i++){        
          
           sigma[i][0] = LAMBDA*(epsilon[i][0]+epsilon[i][1]+epsilon[i][2]) + 2.0 * MU *epsilon[i][0];
           sigma[i][1] = LAMBDA*(epsilon[i][0]+epsilon[i][1]+epsilon[i][2]) + 2.0 * MU *epsilon[i][1];
           sigma[i][2] = LAMBDA*(epsilon[i][0]+epsilon[i][1]+epsilon[i][2]) + 2.0 * MU *epsilon[i][2];           
           sigma[i][3] = 2.0 * MU * epsilon[i][3]; // τ_xy
           sigma[i][4] = 2.0 * MU * epsilon[i][4]; // τ_xz
           sigma[i][5] = 2.0 * MU * epsilon[i][5]; // τ_yz
           
        }
        return sigma;
    }  

  
    // Montar matriz B (6x24) com traco das deformações calculado no centro do elemento    
    public double[][] montarMatrizB(double xi, double eta, double zeta){
    
                    double[][] dN_dX = calculardN_dXYZ(xi, eta, zeta);
                    double[][] dN_dX0 = calculardN_dXYZ(0, 0, 0);
                    double[][] B = new double[6][24];
                    
                    for (int a=0; a<8; a++) {
                        double dNdx = dN_dX[a][0];
                        double dNdy = dN_dX[a][1];
                        double dNdz = dN_dX[a][2];
                        double dNdx0 = dN_dX0[a][0];
                        double dNdy0 = dN_dX0[a][1];
                        double dNdz0 = dN_dX0[a][2];

                        int base = 3*a;
                        // Linha 0: ε_xx = ∂u_x/∂x
                        B[0][base+0] = (2.0/3.0) * dNdx + (1.0/3.0) * dNdx0;
                        B[0][base+1] = -(1.0/3.0) * dNdy + (1.0/3.0) * dNdy0;
                        B[0][base+2] = -(1.0/3.0) * dNdz + (1.0/3.0) * dNdz0;
                        // Linha 1: ε_yy = ∂u_y/∂y
                        B[1][base+0] = -(1.0/3.0) * dNdx + (1.0/3.0) * dNdx0;
                        B[1][base+1] = (2.0/3.0) * dNdy + (1.0/3.0) * dNdy0;
                        B[1][base+2] = -(1.0/3.0) * dNdz + (1.0/3.0) * dNdz0;
                        // Linha 2: ε_zz = ∂u_z/∂z
                        B[2][base+0] = -(1.0/3.0) * dNdx + (1.0/3.0) * dNdx0;
                        B[2][base+1] = -(1.0/3.0) * dNdy + (1.0/3.0) * dNdy0;
                        B[2][base+2] = (2.0/3.0) * dNdz + (1.0/3.0) * dNdz0;
                        // Linha 3: γ_xy = ∂u_x/∂y + ∂u_y/∂x
                        B[3][base+0] = dNdy;
                        B[3][base+1] = dNdx;
                        // Linha 4: γ_xz = ∂u_x/∂z + ∂u_z/∂x
                        B[4][base+0] = dNdz;
                        B[4][base+2] = dNdx;
                        // Linha 5: γ_yz = ∂u_y/∂z + ∂u_z/∂y
                        B[5][base+1] = dNdz;
                        B[5][base+2] = dNdy;
                    }
                    return B;
      }   
      
      
      public double[] forcaNodalDeStress(double[][] delta_sigma) {

       // Vetor para acumular as forças nodais de todos os 8 pontos de Gauss [24]
        double[] f_elem = new double[24];

      // Coordenadas de Gauss para ordem 2: ± 1/sqrt(3)
        double g = 1.0 / Math.sqrt(3.0);
        double[] gaussCoords = {-g, g};
        int Gauss = 0;
    
      // Os pesos de Gauss em 1D para 2 pontos são ambos 1.0.
      // O peso total no domínio 3D [-1,1]^3 para cada um dos 8 pontos é w_ξ * w_η * w_ζ = 1.0.

      // ── LOOP PELOS 8 PONTOS DE GAUSS (2 x 2 x 2) ──
        
        for (int i = 0; i < 2; i++) {
           double xi = gaussCoords[i];
        
            for (int j = 0; j < 2; j++) {
                double eta = gaussCoords[j];
            
                for (int k = 0; k < 2; k++) {
                   double zeta = gaussCoords[k];

                // ── 1. OBTER MATRIZ B NO PONTO DE GAUSS ATUAL (com traço no centro) ──
                double[][] B = montarMatrizB(xi, eta, zeta); // [6][24]

                // ── 2. CALCULAR O JACOBIANO E O DETERMINANTE ──                
                
                JacobianoResult jR = calcularJacobiano(xi, eta, zeta);                
                double detJ = jR.det;
                

                if (Math.abs(detJ) < 1e-12) {
                    throw new RuntimeException("Determinante do Jacobiano nulo ou negativo em um ponto de Gauss do elemento");
                }

                // Volume infinitesimal dV = det(J) * peso_gauss_3d (onde peso_gauss_3d = 1.0)
                double dV = detJ * 1.0;

                // ── 3. MULTIPLICAR B^T · delta_sigma E ACUMULAR ──
                // B^T[24][6] × delta_sigma[6] = contribuição para f_elem[24]              
                
                for (int m = 0; m < 24; m++) {
                    double somaPonto = 0.0;
                    for (int n = 0; n < 6; n++) {
                        somaPonto += B[n][m] * delta_sigma[Gauss][n];
                    }
                    f_elem[m] += somaPonto * dV;                    
                } 
                Gauss += 1;
            }
        }
    }

    return f_elem;
  }
  
}
   

