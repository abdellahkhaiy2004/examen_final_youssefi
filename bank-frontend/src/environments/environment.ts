/**
 * Runtime configuration of the banking UI.
 * The browser only talks to the API gateway, which routes to the microservices via Eureka.
 */
export const environment = {
  production: true,
  apiUrl: 'http://localhost:8080',
};
