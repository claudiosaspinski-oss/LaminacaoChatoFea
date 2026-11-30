import java.util.*;

/**
 * Calcula os deslocamentos prescritos para um incremento de laminação 
 * O incremento é gerado por uma rotação deltaTeta do cilindro
 * É suposto que os pontos em contato com a superfície do cilindro girem com ele.
 * Além disso é usada a simetria que permite calcular apenas um quarto da barra:
 * Os pontos em x = 0 não se movem lateralmente, e os pontos com z = 0 não se movem
 * para cima ou para baixo.
 */
public class CondicoesDeContorno {

    // --- INFORMAÇÕES DO INCREMENTO ---
    
    private final double deltaTeta;
    private final int numeroIncremento;   // 0 = inicial, 1 = primeiro deslocamento, etc.  
    private double[] forca;
    
    
    // --- GEOMETRIA DO CILINDRO ---
    private final double centro_z;         // coordenada z do centro do cilindro (m)
    private final double raio;            // raio do cilindro (m)   
    private final double atrito = 0.5;    // coeficiente de atrito entre cilindro e barra, estimado segundo Ekelund

    // --- REGIÃO DE CONTATO (calculada automaticamente a partir da malha) ---
    private final double y_min_contato;    // início do arco de contato (m)
    private final double y_max_contato;    // fim do arco de contato (m)

    // --- MALHA ---    
    private double[][] pontosMalha; 
    private Barra barra;
    
    
    // --- SAÍDA ---
    private final List<DeslocamentoPrescrito> deslocamentos;

    /**
     * Construtor principal.
     *
     * @param numeroIncremento Índice do incremento (0 = inicial, 1 = primeiro, ...)
     * @param pontosMalha Lista de pontos da Barra (Ponto)
     * @param raioCilindro_m Raio do cilindro (m)
     * @param centroZCilindro_m Coordenada z do centro do cilindro (m)
     * @param y_min_contato_m Início do arco de contato em y (m)
     * @param y_max_contato_m Fim do arco de contato em y (m)
     * @param forca Compara a força lateral com a força máxima de atrito, fixando
     * lateralmente um nó em contato com o cilindro se não exceder essa última
     */
    public CondicoesDeContorno (double angulo, int numeroIncremento,
                      double[][] pontosMalha,
                      double raioCilindro_m, double centroZCilindro_m,
                      double y_min_contato_m, double y_max_contato_m, double[] forca) {

        this.deltaTeta = angulo;        
        this.numeroIncremento = numeroIncremento;
        this.raio = raioCilindro_m;
        this.centro_z = centroZCilindro_m;
        this.y_min_contato = y_min_contato_m;
        this.y_max_contato = y_max_contato_m;
        this.pontosMalha = pontosMalha;
        this.forca = forca;
       
        
        // Lista de saída
        List<DeslocamentoPrescrito> lista = new ArrayList<>();
        
        
        // Para cada ponto da malha, verificar todas as condições
        for (int p=0;p<pontosMalha.length;p++) {
            double x_ponto = pontosMalha[p][0];
            double y_ponto = pontosMalha[p][1];
            double z_ponto = pontosMalha[p][2];
            

            // --- 1. CONDIÇÃO DE CONTATO COM O CILINDRO ---  
            
            boolean emRegiaoContato = (y_ponto >= y_min_contato_m && y_ponto <= y_max_contato_m);            

            // Inicializar DOFs
            boolean[] fixo = new boolean[3]; // x, y, z
            double[] desloc = new double[3]; // x, y, z

            boolean pontoEmContato = false;
            

            if (emRegiaoContato){ 
                // Verificar se, na região do arco de contato, o ponto está DENTRO ou na superfície do cilindro                      
               
                  
                double radicando = raio * raio - y_ponto * y_ponto;
               
                if (radicando > -1e-15) { // tolerância numérica (raiz real)
                    double raiz = Math.sqrt(Math.max(radicando, 0.0));
                    double z_superficie = centro_z - raiz;                 

                    if (z_ponto > z_superficie - 1e-15) {
                        // Ponto está no interior ou na superfície do cilindro
                        pontoEmContato = true;                        
                          
                        // Gira o cilindro em deltaTeta para achar nova posição do ponto                        
                        
                        // novo_z                        
                        fixo[2] = true;  // fixa z                        
                        desloc[2] = deslocamentoZNoGiro(y_ponto, z_ponto);
                        
                        // novo_y                         
                        fixo[1] = true;  // fixa y                      
                        desloc[1] = deslocamentoYNoGiro(y_ponto, z_ponto);
                       
                        
                        // novo_x = x_ponto (com deslocamento lateral)                       
                        if( Math.abs(forca[3*p]) > atrito * Math.abs(forca[3*p+2] + 1e-15)){              
                          fixo[0] = false;                           
                          
                        }
                        else{                          
                          fixo[0] = true;  // fixa x
                          desloc[0] = 0;
                        }
                    }
                }
            }

            // --- 2. SIMETRIA: pontos com x = 0 ---
            if (Math.abs(x_ponto) < 1e-12) {
                fixo[0] = true;   // u_x = 0
                desloc[0] = 0.0;
            }

            // --- 3. BASE: pontos com z = 0 ---
            if (Math.abs(z_ponto) < 1e-12) {
                fixo[2] = true;   // u_z = 0
                desloc[2] = 0.0;
            }         

            
            // Se algum DOF está prescrito, adicionar à lista de saída
            boolean algumFixo = false;
            for (boolean b : fixo) if (b) algumFixo = true;

            if (algumFixo) {              
                lista.add(new DeslocamentoPrescrito(p, pontosMalha[p], fixo.clone(), desloc.clone(), pontoEmContato));
            }
        }

        this.deslocamentos = Collections.unmodifiableList(lista);
    }

    /**
     * Retorna a lista de pontos que têm deslocamentos prescritos neste incremento.
     * Cada objeto contém o ponto, quais DOFs estão fixos e os valores dos deslocamentos.
     */
    public List<DeslocamentoPrescrito> getDeslocamentosPrescritos() {
        return deslocamentos;
    }

    //calcula o deslocamento longitudinal de um ponto que gira deltaTeta com o cilindro    
    public double deslocamentoYNoGiro(double y_ponto, double z_ponto){    
        
        double y2 = y_ponto*Math.cos(deltaTeta) - (z_ponto - centro_z)*Math.sin(deltaTeta);   
        double deslocY =  y2 - y_ponto;
        
        return deslocY; 
    } 
    //calcula o deslocamento de altura de um ponto que gira deltaTeta com o cilindro
    public double deslocamentoZNoGiro(double y_ponto, double z_ponto){       
               
        double z2 = centro_z + y_ponto*Math.sin(deltaTeta) + (z_ponto - centro_z)*Math.cos(deltaTeta);        
        double deslocZ =  z2 - z_ponto;
        
        return deslocZ; 
    } 
    
    
}
