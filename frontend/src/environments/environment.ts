export const environment = {
  production: false,
  apiUrl: 'http://localhost:8080',
  msal: {
    clientId: 'eff8c1db-9b4b-4d07-81c2-88a97e8bc6d3',
    authority: 'https://login.microsoftonline.com/bb946004-775d-4a79-b804-f9d9cef48698',
    redirectUri: 'http://localhost:4200',
    postLogoutRedirectUri: 'http://localhost:4200',
    apiScope: 'api://eff8c1db-9b4b-4d07-81c2-88a97e8bc6d3/access_as_user'
  }
};
