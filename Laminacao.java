import java.util.*;
import java.io.*;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.awt.geom.Path2D;
import java.util.Arrays;


/**
 * Classe principal que solicita dados ao usuário a respeito da seção inicial
 * e, por meio de todas as classes públicas do programa, calcula a seção final.  
 */
public class Laminacao {

    static No[] vertice = new No[8];
    static int[][] conectividade;
    static double[][] matrizK;
    static double ValorDoIncremento;     
    static CondicoesDeContorno incremento;
    static java.util.List<DeslocamentoPrescrito> deslocamentos; 
    static java.util.List<Barra.Ponto> listaPontos; 
    static PlasticidadeCorretora plasticidade;
    static Barra barra;    
    static double[][] pontosPeriferia;
    static double forcaDeLaminacao;
    static double[] forcaDOF;  
    static SolucaoLU solucaoLU;    
    static double[] resultadoElastico;   
    
    
    public static void main(String[] args) {
        //Scanner entrada = new Scanner(System.in);
        // Garante a criação segura de componentes Swing na Event Dispatch Thread
        final double[][] entrada = new double[1][];

        try {
            SwingUtilities.invokeAndWait(() -> {
                EntradaNumericaDialog dialog = new EntradaNumericaDialog(
                    null,
                    "Entrada de 5 Números"
                );
                entrada[0] = dialog.solicitarNumeros();
            });
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }

        double[] numeros = entrada[0];
        if (numeros == null) {
            System.out.println("Operação cancelada pelo usuário.");
            return;
        }

        // A partir daqui, você usa os 5 valores normalmente        
          double larguraInicial = numeros[0];           
          double espessuraInicial = numeros[1];            
          double espessuraFinal = numeros[2];            
          double diametroCilindro = numeros[3];           
          int numCamadas = (int)(numeros[4]+0.001);           
            
        

        System.out.println("=== GERADOR DE BARRA LAMINADA (Malha 3D) ===\n");

        try {            
/*
            System.out.print("Largura inicial da barra (mm): ");
            double larguraInicial = entrada.nextDouble();

            System.out.print("Espessura inicial da barra (mm): ");
            double espessuraInicial = entrada.nextDouble();

            System.out.print("Espessura final da barra (mm): ");
            double espessuraFinal = entrada.nextDouble();

            System.out.print("Diametro do cilindro (mm): ");
            double diametroCilindro = entrada.nextDouble();

            System.out.print("Numero de camadas na espessura (par): ");
            int numCamadas = entrada.nextInt();          
            
            if (numCamadas % 2 != 0) {                
                System.out.println("Erro: numero de camadas deve ser par.");
                return;
            }            
           */
                    
          
            // Criar objeto Barra
            System.out.println("\nGerando malha da barra...");
            barra = new Barra(
                larguraInicial, espessuraInicial, espessuraFinal,
                diametroCilindro, numCamadas
            );     
            

           // System.out.printf("Planilha '%s' gerada com %d pontos.\n", nomeArquivo, barra.getNumPontos());
            System.out.println("\nPropriedades derivadas:");
            System.out.printf("Largura maxima:      %.4f m\n", barra.getLarguraMaxima());
            System.out.printf("Espessura inicial:   %.4f m\n", barra.getEspessuraMaximaInicial());
            System.out.printf("Espessura saida:     %.4f m\n", barra.getEspessuraSaida());
            System.out.printf("Raio do cilindro:    %.4f m\n", barra.getRaioCilindro());
            System.out.printf("Arco de contato:     %.4f m\n", barra.getBarraEmContato());            
            System.out.printf("Camadas (e/l/c):    %d / %d / %d\n",
                            barra.getCamadasEspessura(), barra.getCamadasLargura(), barra.getCamadasComprimento());
                            
            int numElementos = barra.getCamadasEspessura()*barra.getCamadasLargura()*barra.getCamadasComprimento();
            double x;double y;double z;
            double centroCilindro = barra.getCentroCilindro();
            Elemento elemento[] = new Elemento[numElementos];
            conectividade = barra.gerarConectividade();
            double[] x_plastico = new double[3*barra.getNumPontos()];
            double incMax = 100;
            double anguloDeIncremento = barra.getAnguloInicialContato() / incMax;           
            double[][] pontoAtual = new double[barra.getNumPontos()][3];
            forcaDOF = new double[3*barra.getNumPontos()];
            double[][][] sigmaAnt  = new double[elemento.length][8][6];
            for (int inc=1;inc<=incMax;inc++){
             
             for (int i = 0;i<numElementos;i++){              
               for(int j=0;j<8;j++){                
                
                x = barra.getPontos().get(conectividade[i][j]).largura_m + x_plastico[3*conectividade[i][j]]; 
                y = barra.getPontos().get(conectividade[i][j]).comprimento_m + x_plastico[3*conectividade[i][j] + 1];
                z = barra.getPontos().get(conectividade[i][j]).espessura_m + x_plastico[3*conectividade[i][j] + 2];
                
                pontoAtual[conectividade[i][j]][0] = x;
                pontoAtual[conectividade[i][j]][1] = y;
                pontoAtual[conectividade[i][j]][2] = z;                
                
                
                vertice[j] = new No(x,y,z);
                
               }
              
               elemento[i] = new Elemento(vertice);
             }
            
             matrizK = SistemaDeEquacoes.montarKGlobal(barra.getNumPontos(),conectividade, elemento);             
             incremento = new CondicoesDeContorno(anguloDeIncremento, inc,pontoAtual,barra.getRaioCilindro(),centroCilindro,-barra.getBarraEmContato(),0,forcaDOF);            
             deslocamentos = incremento.getDeslocamentosPrescritos();            
             ResultadoReduzido resultado = RedutorSistema.reduzir(matrizK, deslocamentos, matrizK.length);

             double[][] A_reduzido = resultado.getA();
             double[] b_reduzido = resultado.getB();           
           
             resultadoElastico = new double [b_reduzido.length];           
             
             solucaoLU = new SolucaoLU(A_reduzido);
             resultadoElastico = solucaoLU.resolver(b_reduzido);          
           
           
             // ── RECONSTRUIR SOLUÇÃO COMPLETA ──
             double[] x_completo = resultado.reconstruirSolucaoCompleta(resultadoElastico);                 
           
             plasticidade = new PlasticidadeCorretora(barra, conectividade, elemento, x_completo,
         A_reduzido, deslocamentos, sigmaAnt, 0.000001, 50);
         
             PlasticidadeResultado resultadoPlastico = plasticidade.resolver();
             double[] deltaU = resultadoPlastico.getDeslocamentosFinais(); 
             for (int i=0;i<x_plastico.length;i++){
                x_plastico[i] += deltaU[i];
                
             }
             
                double[] fElem = new double [24];
                Arrays.fill(forcaDOF, 0.0);
                for (int e=0;e<numElementos;e++){
                             
                        fElem = elemento[e].forcaNodalDeStress(plasticidade.getSigmaFinalDaInteracao()[e]);
                
                        for (int j = 0; j < 8; j++) {
                            int no_global = conectividade[e][j];
                            for (int d = 0; d < 3; d++) {
                                int dof = 3 * no_global + d;
                                forcaDOF[dof] += fElem[3 * j + d];
                            }              
                        }
                   
                }
              
             
             if (inc == incMax){
                for (DeslocamentoPrescrito dp : deslocamentos) {
                    if (dp.getContato()) {
                        forcaDeLaminacao += forcaDOF[3*dp.getP() + 2];
                    }
                } 
             }             
              
              
                for (int e=0;e<elemento.length;e++){               
                  for (int g=0;g<8;g++){
                     for (int s=0;s<6;s++){
                         sigmaAnt[e][g][s] = plasticidade.getSigmaFinalDaInteracao()[e][g][s];                  
                     }                 
                  }
                }      
            
             int interacoes = resultadoPlastico.getNumIteracoes();System.out.println("incremento da barra " + inc);        
                      
            }
            
        exibirSecaoReta(pontoAtual,barra.getNumPontos());
            
        } catch (Exception e) {
            System.err.println("Ocorreu um erro:");
            e.printStackTrace();
        }      
        
    }
    
    // Método para chamar a visualização
    public static void exibirSecaoReta(double[][] pontoAtual, int numPontos) {
        // 1. Filtrar nós da periferia da seção que estava no início do arco de contato
        // e que foi totalmente laminada, chegando ao final dele.           
       
       
        pontosPeriferia = new double[barra.getCamadasEspessura()+barra.getCamadasLargura()][2];
        
        listaPontos = barra.getPontos(); 
        int j=0;
            for (Barra.Ponto p : listaPontos) {
                if (p.contato) {
                    if ((pontoAtual[p.indice][0] > 1e-12) && (pontoAtual[p.indice][0] > 0.999 * barra.getLarguraMaxima() || pontoAtual[p.indice][2] > 0.999*barra.getEspessuraSaida())){
                        pontosPeriferia[j][0] = pontoAtual[p.indice][0];
                        pontosPeriferia[j][1] = pontoAtual[p.indice][2];
                        j++;   
                    }                 
                }                
            }
       
        int totalPontos = pontosPeriferia.length;    
        
        //Conversão para coordenadas polares
        double[][] PontoPolar = new double [totalPontos][2];
        double raio = 0;
        double angulo = 0;       
        
        for (int i=0;i<totalPontos;i++){
            
            raio = Math.sqrt(pontosPeriferia[i][0]*pontosPeriferia[i][0] + pontosPeriferia[i][1]*pontosPeriferia[i][1]);
            angulo = Math.atan2(pontosPeriferia[i][1], pontosPeriferia[i][0]);
            PontoPolar[i][0] = raio;
            PontoPolar[i][1] = angulo;
        }  
        double[][] polarOrdenado = ordenarPolar(PontoPolar);  
        
        //Reconversão para coordenadas cartesianas
        for (int i=0;i<totalPontos;i++){
           pontosPeriferia[i][0] = polarOrdenado[i][0] * Math.cos(polarOrdenado[i][1]);
           pontosPeriferia[i][1] = polarOrdenado[i][0] * Math.sin(polarOrdenado[i][1]);        
        }            
        
        // Criar a interface gráfica para exibir a seção inteira
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Seção Reta Transversal - Laminação a Quente");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);

            PainelSecao painel = new PainelSecao();
            frame.add(painel);
            frame.setVisible(true);
        });
    }

    // Painel customizado para renderizar a seção completa espelhada
    private static class PainelSecao extends JPanel {
        
        
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int larguraTela = getWidth();
            int alturaTela = getHeight();           

            // Encontrar os limites máximos para escala
            double maxX = 0;
            double maxZ = 0;
            for (int i=0;i<pontosPeriferia.length;i++) {
                if (pontosPeriferia[i][0] > maxX) maxX = pontosPeriferia[i][0];
                if (pontosPeriferia[i][1] > maxZ) maxZ = pontosPeriferia[i][1];
            }            

            // Margens e fator de escala para centralizar a figura na janela
            double margem = 60;
            double escalaX = (larguraTela - 2 * margem) / (2.0 * (maxX == 0 ? 1 : maxX));
            double escalaZ = (alturaTela - 2 * margem) / (2.0 * (maxZ == 0 ? 1 : maxZ));
            double escala = Math.min(escalaX, escalaZ);

            double centroX = larguraTela / 2.0;
            double centroZ = alturaTela / 2.0;

            // Desenhar eixos de referência (centro geométrico)
            g2d.setColor(Color.LIGHT_GRAY);
            g2d.drawLine((int) margem, (int) centroZ, (int) (larguraTela - margem), (int) centroZ);
            g2d.drawLine((int) centroX, (int) margem, (int) centroX, (int) (alturaTela - margem));

            // Construir os caminhos para a seção completa espelhada nos 4 quadrantes
            // O perfil do 1/4 vai de z = 0 até z = maxZ (espessura final / 2) e x = 0 até x = largura máxima.
            // Para a seção inteira:
            // - Lado direito superior: (x, z)
            // - Lado direito inferior: (x, -z)
            // - Lado esquerdo inferior: (-x, -z)
            // - Lado esquerdo superior: (-x, z)

            Path2D caminhoSecao = new Path2D.Double();
            boolean primeiro = true;
            
            caminhoSecao.moveTo(centroX, centroZ + maxZ* escala);
            for (int i=0;i<pontosPeriferia.length;i++) 
                caminhoSecao.lineTo(centroX + pontosPeriferia[i][0] * escala, centroZ + maxZ * escala);
            
            caminhoSecao.moveTo(centroX, centroZ + maxZ* escala);
            for (int i=0;i<pontosPeriferia.length;i++) 
                caminhoSecao.lineTo(centroX - pontosPeriferia[i][0] * escala, centroZ + maxZ* escala);
            
            caminhoSecao.moveTo(centroX, centroZ - maxZ* escala);
            for (int i=0;i<pontosPeriferia.length;i++) 
                caminhoSecao.lineTo(centroX + pontosPeriferia[i][0] * escala, centroZ - maxZ* escala);
            
            caminhoSecao.moveTo(centroX, centroZ - maxZ* escala);
            for (int i=0;i<pontosPeriferia.length;i++) 
                caminhoSecao.lineTo(centroX - pontosPeriferia[i][0] * escala, centroZ - maxZ* escala);
                      

            // 1. Subindo pelo lado direito (z de 0 até maxZ)
            for (int i=0;i<pontosPeriferia.length;i++) {
                double px = centroX + pontosPeriferia[i][0] * escala;
                double pz = centroZ - pontosPeriferia[i][1] * escala; // Inverte eixo y da tela (para cima é negativo em Java 2D)
                if (primeiro) {
                    caminhoSecao.moveTo(px, pz);
                    primeiro = false;
                } else {
                    caminhoSecao.lineTo(px, pz);
                }
            }

            // 2. Do topo direito para o topo esquerdo (espelhamento em x)
            // Pegamos os pontos em ordem decrescente de z para fechar o contorno superior de forma suave
            for (int i = pontosPeriferia.length - 1; i >= 0; i--) {
                
                double px = centroX - pontosPeriferia[i][0] * escala;
                double pz = centroZ - pontosPeriferia[i][1] * escala;
                caminhoSecao.lineTo(px, pz);
            }

            // 3. Descendo pelo lado esquerdo inferior (z de maxZ até 0 com x negativo)
            for (int i=0;i<pontosPeriferia.length;i++) {
                double px = centroX - pontosPeriferia[i][0] * escala;
                double pz = centroZ + pontosPeriferia[i][1] * escala;
                caminhoSecao.lineTo(px, pz);
            }

            // 4. Do canto inferior esquerdo para o canto inferior direito
            for (int i = pontosPeriferia.length - 1; i >= 0; i--) {
               
                double px = centroX + pontosPeriferia[i][0] * escala;
                double pz = centroZ + pontosPeriferia[i][1] * escala;
                caminhoSecao.lineTo(px, pz);
            }

            caminhoSecao.closePath();

            // Preenchimento e contorno da seção
            g2d.setColor(new Color(100, 149, 237, 120)); // Azul claro translúcido
            g2d.fill(caminhoSecao);

            g2d.setColor(new Color(25, 25, 112)); // Azul escuro para a borda
            g2d.setStroke(new BasicStroke(2.5f));
            g2d.draw(caminhoSecao);

            // Informações textuais na tela
            g2d.setColor(Color.DARK_GRAY);
            g2d.setFont(new Font("Arial", Font.BOLD, 14));
            g2d.drawString("Largura Máxima estimada (mm): " + String.format("%.2f", maxX * 2000), (int) margem, (int) margem - 10);
            g2d.drawString("Área estimada (mm2): " + String.format("%.2f", area()), (int) larguraTela - 250, (int) margem - 10);
            g2d.drawString("Espessura Final(mm): " + String.format("%.2f", barra.getEspessuraSaida() * 2000), (int) margem, alturaTela - 10);            
            g2d.drawString("Força estimada(tf): " + String.format("%.2f", -200 * forcaDeLaminacao), (int) larguraTela - 250, alturaTela - 10);
        }
        
    }
    public static double[][] ordenarPolar(double[][] desord) {
        // Cria a matriz ord com o mesmo tamanho de desord
        double[][] ord = new double[desord.length][2];
        
        // Copia os elementos do vetor desordenado para o ordenado
        for (int i = 0; i < desord.length; i++) {
            ord[i][0] = desord[i][0];
            ord[i][1] = desord[i][1];
        }
        
        // Algoritmo artesanal (Selection Sort)
        int n = ord.length;
        for (int i = 0; i < n - 1; i++) {
            int indiceMenor = i;
            
            // Procura o menor elemento no restante dos ângulos das coordenadas polares
            for (int j = i + 1; j < n; j++) {
                if (ord[j][1] < ord[indiceMenor][1]) {
                    indiceMenor = j;
                }
            }
            
            // Troca o menor elemento encontrado com o elemento da posição atual (i)
            double temp1 = ord[indiceMenor][1];
            double temp0 = ord[indiceMenor][0];
            
            ord[indiceMenor][1] = ord[i][1];
            ord[indiceMenor][0] = ord[i][0];
            
            ord[i][1] = temp1;
            ord[i][0] = temp0;
        }
        
        return ord;
    }
    
    public static double area(){
      double area = 0;
      
      for (int i=0;i<pontosPeriferia.length-1;i++)       
          area += (pontosPeriferia[i][0] * pontosPeriferia[i+1][1] - pontosPeriferia[i][1] * pontosPeriferia[i+1][0]);
      
      area += pontosPeriferia[pontosPeriferia.length-1][0] * barra.getEspessuraSaida();
      
      return 2000000 * area;
        
    }   
    
}
