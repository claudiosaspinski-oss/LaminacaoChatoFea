## Download

[Baixar a versão mais recente](https://github.com/claudiosaspinski-oss/LaminacaoChatoFea/releases/download/v1.0.0/LaminacaoChato.jar)


# LaminacaoChatoFea
Simulador de alargamento e força na laminação a quente de uma barra chata de aço, usando elementos finitos.

A entrada de dados gráfica solicita a largura e espessura de entrada de uma barra de seção retangular, a espessura de saída (correspondente ao espaçamento entre os cilindros lisos), o diâmetro desses cilindros e o número de camadas na espessura.

Os elementos são hexaedros de 8 nós. A malha gerada aproveita a simetria da situação. Quando se escolhe por exemplo 6 camadas na espessura, a malha terá um total de 108 elementos, com 3 camadas na espessura e 3 na largura (portanto um quarto da seção) e 12 no comprimento. O objetivo é estudar a situação de laminação contínua, descartando os efeitos transientes de cabeça e cauda. Assim, metade da barra (6 camadas) é inicializada antes dos cilindros, um quarto (3 camadas) no arco de contato e um quarto (3 camadas) após os cilindros. As porções já entre os cilindros e depois deles tem a mesma largura da barra inicial, e um dos objetivos é exatamente verificar o alargamento durante o processo.

O cálculo acontece em passos angulares correspondentes a 1/100 do ângulo de contato inicial. Em cada passo, os pontos da malha em contato com o cilindro são forçados a girar com eles para sua nova posição. Como consequência desse deslocamento forçado, e supondo a princípio regime elástico, todos os elementos ficam sob tensão e os deslocamentos dos nós (U) são determinados resolvendo o sistema de equações KU=F, onde K é a matriz de rigidez. 

Para os elementos onde as tensões superam o limite de escoamento pelo critério de Von Mises, o tensor de tensões é recalculado pelo algorítmo de retorno radial, supondo ausência de encruamento. Quando isso é feito para toda a malha há um desbalanceamento entre as forças nos nós correspondentes às tensões menores (para obedecer ao limite de escoamento) e as necessárias para explicar os deslocamentos elásticos. Esse acordo é conseguido por um método interativo, ao longo do qual parte dos deslocamentos é convertido para plástico, exigindo constância de volume e fluxo de material proporcional às componentes deviatórias do tensor de tensões. 

Quando um passo está concluído, as tensões de cada elemento são transportadas para o passo seguinte, já que o processo é contínuo sem descarregamento. A divisão em passos é apenas metodológica. O cálculo acaba quando os pontos que estavam no início do arco de contato chegam ao seu fim. Na última interação portanto se admite ter chegado a um estado estacionário, e tanto o perfil do alargamento na saída dos cilindros como a força vertical sobre o cilindro são calculados. 

A saída é gráfica mostrando o perfil do alargamneto da seção laminada bem com sua área e força de laminação. 

A temperatura de laminação é considerada em torno dos 1000 graus Celsius, com o módulo de elasticidade caindo dos 210000 MPa a frio para 100000 Mpa, e o coeficiente de Poisson aumentando de 0,30 para 0,32. O limite de escoamento é estimado em 70 MPa. 

A barra é arrastada pelos cilindros, mas se admite deslizamento lateral, desde que as forças nessa direção superem a força de atrito F = mu N, onde o coeficiente de atrito é o estimado por Ekelund para essas temperaturas: 0.5. 

A integração plena nos 8 pontos de Gauss resulta em distorção devido ao travamento volumétrico nesses elementos. Por isso a parte puramente volumétrica, correspondente ao traço do tensor de deformações é integrada apenas no centro dos elementos.

Para rodar o programa é só digitar java -jar LaminacaoChato.jar no terminal do linux ou no prompt de comando do Windows. 
