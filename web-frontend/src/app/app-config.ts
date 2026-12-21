/** Adresses de l'environnement de développement. En production : variables de build. */
export const APP = {
  gateway: 'http://localhost:8080',                    // seul point d'entrée vers les microservices
  keycloak: 'http://localhost:8180/realms/ticketflow', // l'issuer : identique au "iss" du token
};
