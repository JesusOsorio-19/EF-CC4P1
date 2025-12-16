#!/bin/bash

# Script de Testing de Carga - Sistema Distribuido de Sentimientos
# Envía múltiples requests simultáneos al sistema

# Colores para output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Configuración
NUM_REQUESTS=${1:-100}  # Default: 100 requests
WORKER_HOST=${2:-localhost}
WORKER_PORT=${3:-5000}
OUTPUT_DIR="test-results"

echo -e "${BLUE}========================================${NC}"
echo -e "${BLUE}  Test de Carga - Clasificador${NC}"
echo -e "${BLUE}========================================${NC}"
echo ""
echo -e "${YELLOW}Configuración:${NC}"
echo -e "  Requests: ${NUM_REQUESTS}"
echo -e "  Host: ${WORKER_HOST}"
echo -e "  Puerto: ${WORKER_PORT}"
echo ""

# Crear directorio de resultados
mkdir -p ${OUTPUT_DIR}
TIMESTAMP=$(date +%Y%m%d_%H%M%S)
RESULT_FILE="${OUTPUT_DIR}/test_${TIMESTAMP}.txt"

# Array de frases de prueba
FRASES=(
    "esta película es excelente y genial"
    "servicio horrible y terrible atención"
    "producto fantástico de buena calidad"
    "experiencia pésima y decepcionante"
    "comida deliciosa y ambiente perfecto"
    "lugar sucio y desagradable"
    "actuación brillante e increíble"
    "trama aburrida y predecible"
    "hotel limpio con excelente servicio"
    "habitación sucia con mal olor"
)

# Función para enviar request
send_request() {
    local id=$1
    local frase="${FRASES[$((RANDOM % ${#FRASES[@]}))]}"
    local start=$(date +%s.%N)
    
    # Simular envío de request (ajustar según tu implementación)
    # Aquí deberías usar tu cliente real
    sleep 0.1  # Simular latencia de red
    
    local end=$(date +%s.%N)
    local duration=$(echo "$end - $start" | bc)
    
    echo "Request ${id}: ${duration}s - ${frase}" >> ${RESULT_FILE}
    
    # Mostrar progreso cada 10 requests
    if [ $((id % 10)) -eq 0 ]; then
        echo -ne "${GREEN}Progreso: ${id}/${NUM_REQUESTS} ($(( id * 100 / NUM_REQUESTS ))%)${NC}\r"
    fi
}

# Inicio del test
echo -e "${YELLOW}Iniciando test de carga...${NC}"
echo "==================================" > ${RESULT_FILE}
echo "Test de Carga - $(date)" >> ${RESULT_FILE}
echo "==================================" >> ${RESULT_FILE}
echo "" >> ${RESULT_FILE}

START_TIME=$(date +%s.%N)

# Enviar requests en paralelo (máximo 20 simultáneos)
MAX_PARALLEL=20
for ((i=1; i<=${NUM_REQUESTS}; i++)); do
    send_request $i &
    
    # Limitar concurrencia
    if [ $((i % MAX_PARALLEL)) -eq 0 ]; then
        wait
    fi
done

# Esperar a que terminen todos
wait

END_TIME=$(date +%s.%N)
TOTAL_TIME=$(echo "$END_TIME - $START_TIME" | bc)

# Calcular estadísticas
echo "" >> ${RESULT_FILE}
echo "==================================" >> ${RESULT_FILE}
echo "RESULTADOS" >> ${RESULT_FILE}
echo "==================================" >> ${RESULT_FILE}
echo "Total de requests: ${NUM_REQUESTS}" >> ${RESULT_FILE}
echo "Tiempo total: ${TOTAL_TIME}s" >> ${RESULT_FILE}
THROUGHPUT=$(echo "scale=2; ${NUM_REQUESTS} / ${TOTAL_TIME}" | bc)
echo "Throughput: ${THROUGHPUT} req/s" >> ${RESULT_FILE}

# Mostrar resultados
echo ""
echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}  TEST COMPLETADO${NC}"
echo -e "${GREEN}========================================${NC}"
echo ""
echo -e "${BLUE}Resultados:${NC}"
echo -e "  Total requests: ${GREEN}${NUM_REQUESTS}${NC}"
echo -e "  Tiempo total: ${GREEN}${TOTAL_TIME}s${NC}"
echo -e "  Throughput: ${GREEN}${THROUGHPUT} req/s${NC}"
echo ""
echo -e "Resultados guardados en: ${YELLOW}${RESULT_FILE}${NC}"
echo ""

exit 0