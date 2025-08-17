#!/bin/bash

# Fast Notification System Kubernetes Deployment Script

set -e

echo "🚀 Starting Fast Notification System deployment to Kubernetes..."

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Check if kubectl is installed
if ! command -v kubectl &> /dev/null; then
    print_error "kubectl is not installed. Please install kubectl first."
    exit 1
fi

# Check if Docker is running (for image building)
if ! docker info &> /dev/null; then
    print_error "Docker is not running. Please start Docker first."
    exit 1
fi

print_status "Building Docker image..."
cd ..
docker build -t fast-notification:latest .
print_success "Docker image built successfully"

print_status "Creating namespace..."
kubectl apply -f k8s/namespace.yml
print_success "Namespace created"

print_status "Deploying MongoDB..."
kubectl apply -f k8s/mongodb.yml
print_success "MongoDB deployed"

print_status "Deploying Redis..."
kubectl apply -f k8s/redis.yml
print_success "Redis deployed"

print_status "Deploying Kafka cluster..."
kubectl apply -f k8s/kafka.yml
print_success "Kafka cluster deployed"

print_status "Waiting for infrastructure to be ready..."
kubectl wait --for=condition=ready pod -l app=mongodb -n fast-notification --timeout=300s
kubectl wait --for=condition=ready pod -l app=redis -n fast-notification --timeout=300s
kubectl wait --for=condition=ready pod -l app=zookeeper -n fast-notification --timeout=300s
kubectl wait --for=condition=ready pod -l app=kafka -n fast-notification --timeout=300s
print_success "Infrastructure is ready"

print_status "Deploying Fast Notification application..."
kubectl apply -f k8s/fast-notification-app.yml
print_success "Application deployed"

print_status "Deploying monitoring stack..."
kubectl apply -f k8s/monitoring.yml
print_success "Monitoring stack deployed"

print_status "Waiting for application to be ready..."
kubectl wait --for=condition=ready pod -l app=fast-notification-app -n fast-notification --timeout=300s
print_success "Application is ready"

echo ""
print_success "🎉 Fast Notification System deployed successfully!"
echo ""

# Display useful information
print_status "Useful commands:"
echo "📊 Check application status:"
echo "   kubectl get pods -n fast-notification"
echo ""
echo "📈 View application logs:"
echo "   kubectl logs -l app=fast-notification-app -n fast-notification -f"
echo ""
echo "🔍 Port forward to access services locally:"
echo "   kubectl port-forward svc/fast-notification-service 8080:8080 -n fast-notification"
echo "   kubectl port-forward svc/prometheus-service 9090:9090 -n fast-notification"
echo "   kubectl port-forward svc/grafana-service 3000:3000 -n fast-notification"
echo ""
echo "🌐 Access points (after port forwarding):"
echo "   Application: http://localhost:8080"
echo "   Swagger UI: http://localhost:8080/swagger-ui.html"
echo "   Actuator: http://localhost:8080/actuator"
echo "   Prometheus: http://localhost:9090"
echo "   Grafana: http://localhost:3000 (admin/admin123)"
echo ""
echo "📊 Scale application:"
echo "   kubectl scale deployment fast-notification-app --replicas=5 -n fast-notification"
echo ""
echo "🗑️  Clean up:"
echo "   kubectl delete namespace fast-notification"

print_status "Deployment completed! 🚀"