# Fast Notification Service Makefile

.PHONY: help docker-up docker-down docker-logs docker-clean build run test

help: ## Show this help message
	@echo "Fast Notification Service Commands:"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "\033[36m%-20s\033[0m %s\n", $$1, $$2}'

docker-up: ## Start MongoDB with Docker Compose
	docker-compose up -d
	@echo "MongoDB started at localhost:27017"
	@echo "Mongo Express UI available at http://localhost:8081"

docker-down: ## Stop MongoDB containers
	docker-compose down

docker-logs: ## Show MongoDB logs
	docker-compose logs -f mongodb

docker-clean: ## Remove containers and volumes
	docker-compose down -v
	docker system prune -f

build: ## Build the Spring Boot application
	mvn clean compile

test: ## Run tests
	mvn test

run: ## Run the Spring Boot application
	mvn spring-boot:run

dev: docker-up build run ## Start development environment (MongoDB + Spring Boot)

stop: docker-down ## Stop all services

status: ## Check service status
	@echo "Docker containers:"
	@docker-compose ps
	@echo ""
	@echo "Application should be running on http://localhost:8080"
	@echo "MongoDB UI available at http://localhost:8081"
