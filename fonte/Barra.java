import java.util.*;
import java.text.*;

/**
 * Representa uma barra de seção retangular com malha de pontos 3D.
 * As coordenadas seguem: largura (x), espessura (z), comprimento (y).
 */
public class Barra {

    // --- CONSTANTES DO MATERIAL ---
    
    // Usa-se uma estimativa de queda de 50% no módulo de Elasticidade
    // e um coeficiente de Poisson levemente maior para a laminação a quente.
    //Considera-se uma temperatura em torno de 1000 graus Celsius.
    // A partir desses valores calcula-se os parâmetros de Lamé:
    // lambda = E*nu / ((1+nu)(1-2*nu))
    // mu = E / (2 * (1 + nu))
    private static final double LAMBDA_LAME = 10000 * 0.32 / ((1+0.32)*(1-2*0.32)); // MPa
    private static final double MU_LAME = 100000 / (2 * (1 + 0.32));      // MPa      
    private static final double ESCOAMENTO = 70.0;      // MPa

    // --- PROPRIEDADES DEFINIDORAS ---
    
    private final double larguraInicial_m;
    private final double espessuraInicial_m;
    private final double espessuraSaida_m;
    private final double raioCilindro_m;    

    // --- PROPRIEDADES DERIVADAS ---
   
    private double larguraMaxima_m;
    private final double espessuraMaximaInicial_m;
    private final double barraEmContato_m;
    private double comprimentoMinimo_m;
    private double comprimentoMaximo_m;
    private double comprimentoTotal_m;
    private double anguloInicialContato_m;
    private double centroCilindro_m;
    

    // --- MALHA ---
    private final List<Ponto> pontos;
    private final int camadasEspessura;
    private final int camadasLargura;
    private final int camadasComprimento;
    private final int totalElementos;
    private boolean contato = false;
    

    /**
     * Ponto da malha com 3 coordenadas e propriedades derivadas.
     */
    public static class Ponto {
        public final int indice;          // numeracao sequencial
        public final int idxLargura;      // indice na direcao largura
        public final int idxEspessura;    // indice na direcao espessura
        public final int idxComprimento;  // indice na direcao comprimento

        public double largura_m;     // coordenada x
        public double espessura_m;   // coordenada z
        public double comprimento_m; // coordenada y

        public double espessuraMaximaLocal_m; // espessura max nesse comprimento
        public boolean contato;
               
        public Ponto(int indice, int idxL, int idxC, int idxE,
                     double l, double c, double e, double espMaxLocal, boolean contato) {
            this.indice = indice;
            this.idxLargura = idxL;
            this.idxEspessura = idxE;
            this.idxComprimento = idxC;
            this.largura_m = l;
            this.espessura_m = e;
            this.comprimento_m = c;
            this.espessuraMaximaLocal_m = espMaxLocal;
            this.contato = contato;
        }

        @Override
        public String toString() {
            return String.format(Locale.US,
                "Ponto #%d (l=%.6f, e=%.6f, c=%.6f) espMaxLocal=%.6f",
                indice, largura_m, espessura_m, comprimento_m, espessuraMaximaLocal_m);
        }
    }

    /**
     * Construtor: recebe todos os parâmetros definidores em unidades originais.
     */
    public Barra(double larguraInicial_mm, double espessuraInicial_mm,
                 double espessuraFinal_mm, 
                 double diametroCilindro_mm, int numCamadasEspessura) {

       //  Validacao
        
        if (numCamadasEspessura % 2 != 0) {
            throw new IllegalArgumentException("numCamadasEspessura deve ser par");
        }

        // Conversoes para metros
        this.larguraInicial_m      = larguraInicial_mm      / 1000.0;
        this.espessuraInicial_m    = espessuraInicial_mm    / 1000.0;
        double espessuraFinal_m    = espessuraFinal_mm      / 1000.0;
        double diametroCilindro_m  = diametroCilindro_mm    / 1000.0;

        // --- ETAPA 1: Limites geometricos ---
        this.larguraMaxima_m       = larguraInicial_m      / 2.0;        
        this.espessuraMaximaInicial_m = espessuraInicial_m   / 2.0;
        double espessuraSaida_m     = espessuraFinal_m      / 2.0;
        this.espessuraSaida_m       = espessuraSaida_m;
        this.raioCilindro_m         = diametroCilindro_m   / 2.0;
        double deltaH = 2.0 * (espessuraMaximaInicial_m - espessuraSaida_m);
        // Arco de contato: raiz(R * deltaH - deltaH * deltaH / 4)
        this.barraEmContato_m       = Math.sqrt(raioCilindro_m *
                                                deltaH - deltaH*deltaH/4);
        this.anguloInicialContato_m = Math.asin(barraEmContato_m / raioCilindro_m);
        this.centroCilindro_m = espessuraSaida_m + raioCilindro_m;
        this.comprimentoMinimo_m    = -3.0 * barraEmContato_m;
        this.comprimentoMaximo_m    = barraEmContato_m;
        this.comprimentoTotal_m     = comprimentoMaximo_m - comprimentoMinimo_m;
       

        // --- ETAPA 2: Geracao da malha ---
        this.camadasEspessura       = numCamadasEspessura / 2;
        double tamanhoCamadaEspessura = espessuraMaximaInicial_m / camadasEspessura;

        this.camadasLargura         = camadasEspessura;
        double tamanhoCamadaLargura  = larguraMaxima_m / camadasLargura;

        // Comprimento: dividir o arco de contato em 3 camadas        
        int camadasNoArco = 3;
        double tamanhoCamadaComprimento = barraEmContato_m / camadasNoArco;       
        this.camadasComprimento = Math.max(1, (int)Math.round(comprimentoTotal_m/tamanhoCamadaComprimento));  
        
        totalElementos = camadasEspessura*camadasLargura*camadasComprimento;
        
        // Lista que vai armazenar todos os pontos
        List<Ponto> pontosTemp = new ArrayList<>();

        // Gerar pontos na ordem: comprimento (externo) → largura (medio) → espessura (interno)
        int contador = 0;        

        for (int k=0; k<=camadasComprimento; k++) {
              double comprimento_k = comprimentoMinimo_m + k * tamanhoCamadaComprimento;   
                          
          for (int j=0; j<=camadasEspessura; j++) {
                double espessura_j = j * (espessuraMaximaInicial_m / camadasEspessura);

              for (int i=0; i<=camadasLargura; i++) {             
                 double largura_i = i * tamanhoCamadaLargura;
                

                    // --- ETAPA 3: Redefinicao da espessura maxima local ---
                    double espMaxLocal;
                    double centro = espessuraSaida_m + raioCilindro_m;
                    double auxiliar = raioCilindro_m * raioCilindro_m - comprimento_k * comprimento_k;

                    if (comprimento_k < 0.0) {
                        if (auxiliar < 0.0) {
                            espMaxLocal = espessuraMaximaInicial_m;
                        } else {
                            double valorCilindro = centro - Math.sqrt(auxiliar);
                            espMaxLocal = Math.min(espessuraMaximaInicial_m, valorCilindro);
                        }
                    } else {
                        espMaxLocal = espessuraSaida_m;
                    }

                    // Recalcular a coordenada de espessura com base na espessuraMaxima local
                    double espessuraReal_j = (j == 0) ? 0.0 : j * (espMaxLocal / camadasEspessura);
                    if (Math.abs(comprimento_k + barraEmContato_m) < 1e-12){
                        contato = true;
                    }
                    else{
                        contato = false;
                    }                                       
                      pontosTemp.add(new Ponto(contador++, i, k, j,
                                             largura_i, comprimento_k, espessuraReal_j, 
                                             espMaxLocal, contato));
                                             
                }
            }
        }

        this.pontos = Collections.unmodifiableList(pontosTemp);
    }
    // Método que gera e retorna a matriz de conectividade
    public int[][] gerarConectividade() {
        
        int[][] conectividade = new int[totalElementos][8];

        // Loop para passar por cada número sequencial de elemento (0 até totalElementos - 1)
        for (int el = 0; el < totalElementos; el++) {
            
            // Aqui você aplica a sua fórmula matemática para cada um dos 8 nós
            conectividade[el][0] = el/(camadasLargura)+el/(camadasLargura*camadasEspessura)*(camadasLargura+1)+el;
            conectividade[el][1] = conectividade[el][0] + 1;
            conectividade[el][2] = (camadasLargura+1)*(camadasEspessura+1) + conectividade[el][0] + 1;
            conectividade[el][3] = conectividade[el][2] - 1;
            conectividade[el][4] = conectividade[el][0] + camadasLargura + 1;
            conectividade[el][5] = conectividade[el][4] + 1;
            conectividade[el][6] = conectividade[el][2] + camadasLargura + 1;
            conectividade[el][7] = conectividade[el][3] + camadasLargura + 1;
        }

        // Retorna a matriz preenchida
        return conectividade;
    }
    

    /**
     * Retorna a lista imutável de todos os pontos da barra.
     */
    public List<Ponto> getPontos() {
        return pontos;
    }  
    
    

    // --- GETTERS para propriedades derivadas ---

    public double getLarguraMaxima()      { return larguraMaxima_m; }
    public double getEspessuraMaximaInicial() { return espessuraMaximaInicial_m; }
    public double getEspessuraSaida()      { return espessuraSaida_m; }
    public double getRaioCilindro()        { return raioCilindro_m; }
    public double getBarraEmContato()     { return barraEmContato_m; }
    public double getAnguloInicialContato() { return anguloInicialContato_m;  }
    public double getCentroCilindro() {return centroCilindro_m; }
    public double getComprimentoMinimo()   { return comprimentoMinimo_m; }
    public double getComprimentoMaximo()  { return comprimentoMaximo_m; }
    public double getComprimentoTotal()   { return comprimentoTotal_m; }    
    public int getCamadasEspessura()      { return camadasEspessura; }
    public int getCamadasLargura()        { return camadasLargura; }
    public int getCamadasComprimento()   { return camadasComprimento; }
    public int getNumPontos()            { return pontos.size(); }
    public static double getLambda()       {return LAMBDA_LAME;}
    public static double getMu()       {return MU_LAME;}
    public static double getEscoamento()       {return ESCOAMENTO;}
}
