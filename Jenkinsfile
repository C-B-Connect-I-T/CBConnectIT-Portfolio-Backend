// Runs in a Multibranch Pipeline job: Jenkins finds the branches and tags on GitHub, checks out the
// code, and says which one it is building.
pipeline {
    agent any

    options {
        // Two builds at once would fight over the same container, and are heavy for the server
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 40, unit: 'MINUTES')
        timestamps()
    }

    environment {
        PROJECT_NAME = "portfolio-backend"
        DOCKER_NETWORK = "infrastructure_app-network"
    }

    stages {
        stage('Determine Environment') {
            steps {
                script {
                    def environment
                    def version

                    if (env.TAG_NAME) {
                        if (env.TAG_NAME ==~ /^staging-v\d+\.\d+\.\d+$/) {
                            environment = 'staging'
                            version = env.TAG_NAME.replaceFirst(/^staging-v/, '')
                        } else if (env.TAG_NAME ==~ /^v\d+\.\d+\.\d+$/) {
                            environment = 'production'
                            version = env.TAG_NAME.replaceFirst(/^v/, '')
                        } else {
                            error("Unknown tag format: ${env.TAG_NAME}. Use a tag such as staging-v1.0.0 or v1.0.0")
                        }
                    } else if (env.BRANCH_NAME == 'main') {
                        environment = 'develop'
                        version = 'latest'
                    } else {
                        // The stages below only run when ENVIRONMENT is set
                        echo "Nothing to deploy for ${env.BRANCH_NAME}"
                        return
                    }

                    env.ENVIRONMENT = environment
                    env.VERSION = version
                    env.CONTAINER_NAME = "${PROJECT_NAME}-${environment}"

                    // Port mapping (adjust per project)
                    def ports = [develop: '2025', staging: '2026', production: '2027']
                    env.EXPOSED_PORT = ports[environment]

                    echo "Environment: ${ENVIRONMENT}"
                    echo "Version: ${VERSION}"
                    echo "Container: ${CONTAINER_NAME}"
                    echo "Port: ${EXPOSED_PORT}"
                }
            }
        }

        stage('Run Unit Tests') {
            when { expression { env.ENVIRONMENT } }
            steps {
                script {
                    sh './gradlew test --no-daemon --stacktrace'
                }
            }
            post {
                always {
                    junit '**/build/test-results/test/*.xml'
                }
            }
        }

        stage('Run Detekt Analysis') {
            when { expression { env.ENVIRONMENT } }
            steps {
                script {
                    sh './gradlew detekt --no-daemon'
                }
            }
            post {
                always {
                    recordIssues(
                        tools: [detekt(pattern: '**/build/reports/detekt/detekt.xml')]
                    )
                }
            }
        }

        stage('Build Docker Image') {
            when { expression { env.ENVIRONMENT } }
            steps {
                script {
                    // Now build the image with that file present
                    sh "docker build -t ${PROJECT_NAME}-${ENVIRONMENT}:${VERSION} ."

                    // Tag as latest for the environment
                    sh "docker tag ${PROJECT_NAME}-${ENVIRONMENT}:${VERSION} ${PROJECT_NAME}-${ENVIRONMENT}:latest"
                }
            }
        }

        stage('Deploy Container') {
            when { expression { env.ENVIRONMENT } }
            steps {
                // Starts the new version, waits until it answers, and puts the previous version back when it doesn't
                withCredentials([file(credentialsId: "env-file-${ENVIRONMENT}", variable: 'ENV_FILE')]) {
                    withEnv([
                        "IMAGE=${PROJECT_NAME}-${ENVIRONMENT}:${VERSION}",
                        "UPLOADS_DIR=/opt/docker-data/applications/${PROJECT_NAME}/${ENVIRONMENT}/uploads",
                    ]) {
                        sh './ci/deploy.sh'
                    }
                }
            }
        }

        stage('Cleanup Old Images') {
            when { expression { env.ENVIRONMENT } }
            steps {
                script {
                    // Keep only the last 3 versions per environment
                    sh """
                        docker images ${PROJECT_NAME}-${ENVIRONMENT} --format '{{.CreatedAt}}|{{.Repository}}:{{.Tag}}' | \\
                        grep -v -e ':latest\$' -e '<none>' | \\
                        sort -r | \\
                        tail -n +4 | \\
                        cut -d'|' -f2 | \\
                        xargs -r docker rmi || true
                    """
                    // Rebuilds and build steps leave images without a name. Remove the unused ones
                    // after a week: until then Docker reuses them to build faster
                    sh "docker image prune -f --filter until=168h || true"
                }
            }
        }
    }

    post {
        success {
            script {
                if (env.ENVIRONMENT) {
                    echo "✓ Deployment successful: ${PROJECT_NAME}-${ENVIRONMENT}:${VERSION}"
                }
            }
        }
        failure {
            echo "✗ Failed: ${env.TAG_NAME ?: env.BRANCH_NAME}"
        }
        always {
            // Clean workspace
            cleanWs()
        }
    }
}

